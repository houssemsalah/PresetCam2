package com.presetcam.diagnostics.recorder

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.annotation.RequiresApi
import com.presetcam.BuildConfig
import com.presetcam.diagnostics.DiagLevel
import com.presetcam.diagnostics.DiagnosticsLog
import java.io.File
import java.io.IOException
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The on-device crash and freeze recorder (docs/design/crash-reporting.md): Java crashes, native
 * crashes, ANRs and system kills (read from ApplicationExitInfo at the next start), freezes (a
 * main-thread watchdog), preview and capture stalls, slow frames per screen, each filed under the
 * version that had it with the device, memory, screen and last app actions; the crash-loop check
 * at start; and the one Export diagnostics zip. Nothing leaves the phone unless the user exports
 * it. All work is on its own thread except the crash handler, which runs as the process dies.
 *
 * [install] is the first line of Application.onCreate, before native libraries and DiagnosticsLog
 * load, so a crash anywhere after it is recorded; [connect] then adds the app log's lines as
 * breadcrumbs.
 */
class CrashRecorder private constructor(private val app: Application) {
    private val root = File(app.filesDir, "diagnostics/recorder")
    val store = RecordStore(root)
    val version = VersionKey(BuildConfig.VERSION_CODE.toLong(), BuildConfig.VERSION_NAME)
    private val pid = Process.myPid()
    private val session: String = SecureRandom().nextLong().let { java.lang.Long.toHexString(it) }
    private val startWall = System.currentTimeMillis()
    private val startUptime = SystemClock.uptimeMillis()
    private val ringFile = File(root, "ring-$session.bin")

    @Volatile private var diagnostics: DiagnosticsLog? = null
    @Volatile private var ring: BreadcrumbRing? = null
    private val early = ArrayDeque<Triple<Long, Char, String>>()

    @Volatile var lastScreen: String = "(not set yet)"
        private set

    @Volatile private var crashing = false
    private val exitLock = Any()
    private var exitsFiled = false
    @Volatile private var firstFrame = false

    private val startLog = StartLog(File(root, StartLog.NAME))
    private val shortVersion = StartEntry.shortName(version)
    @Volatile private var earlierStarts: List<StartEntry> = emptyList()
    @Volatile private var startCheckMicros = 0L
    @Volatile private var startCheckParts = emptyMap<String, Int>()
    @Volatile private var startCheckAsked = false
    @Volatile private var left = false
    private val _crashLoop = MutableStateFlow(false)

    /** True when the last two starts of this version crashed within a minute (CrashLoop). */
    val crashLoop: StateFlow<Boolean> = _crashLoop.asStateFlow()

    private val stalls = StallWatch(
        uptime = SystemClock::uptimeMillis,
        sink = stallSink(),
        mainStack = { Looper.getMainLooper().thread.stackTrace.toList() },
        busyStacks = ::busyStacks,
    )
    private val frames = FrameCounts()
    private var frameThread: HandlerThread? = null
    private val frameListeners = HashMap<Activity, Window.OnFrameMetricsAvailableListener>()
    @Volatile private var started = 0
    private val sessionLock = Any()
    private var sessionWritten = false

    // Wakes the recorder's thread before its tick is up (the app came to the front).
    private val wake = Semaphore(0)

    // ------------------------------------------------------------------ in front, frame metrics

    private val lifecycle = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityStarted(activity: Activity) {
            started++
            stalls.foreground(true)
            // Wakes the recorder's thread, which ticks slower out of sight, so the freeze watch starts at once.
            wake.release()
        }

        override fun onActivityStopped(activity: Activity) {
            started = (started - 1).coerceAtLeast(0)
            if (started == 0) stalls.foreground(false)
            // The user left: this start did not crash on the way in (a turn of the phone is not leaving).
            if (started == 0 && !activity.isChangingConfigurations) left = true
        }

        override fun onActivityResumed(activity: Activity) {
            runCatching {
                val thread = frameThread ?: HandlerThread("LumoraRecFrames", Process.THREAD_PRIORITY_BACKGROUND).also {
                    it.start()
                    frameThread = it
                }
                val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
                    frames.add(lastScreen, metrics.getMetric(FrameMetrics.TOTAL_DURATION) / NANOS_PER_MS)
                }
                activity.window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
                frameListeners[activity] = listener
            }
        }

        override fun onActivityPaused(activity: Activity) {
            frameListeners.remove(activity)?.let { l -> runCatching { activity.window.removeOnFrameMetricsAvailableListener(l) } }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private val freezeSink = object : FreezeSink {
        override fun stall(ms: Long) {
            store.bump(version, if (ms < 1_000) "stall_500_1000" else "stall_1000_2000")
        }

        override fun freeze(f: FreezeWatchdog.Freeze, ended: Boolean) {
            val startedAt = startWall + (f.startUptimeMs - startUptime)
            val base = "${ExitFiler.fileStamp(startedAt)}_freeze_pid${pid}_${f.number}_"
            val text = buildString {
                appendLine("# Freeze: the main thread did not answer${if (ended) "" else " (still going on when this was written)"}")
                appendLine()
                appendLine("Version: ${version.label}, ${BuildConfig.BUILD_TYPE}")
                appendLine("When: ${ExitFiler.stamp(startedAt)} UTC")
                appendLine("Screen: $lastScreen")
                appendLine("Device: ${deviceLine()}")
                appendLine()
                appendLine(Scrubber.clean(f.text()))
                appendLine()
                append(BreadcrumbRing.format(BreadcrumbRing.read(ringFile)))
            }
            if (ended) {
                store.records(version, RecordKind.FREEZE).filter { it.name == "${base}ongoing.txt" }.forEach { it.delete() }
                store.write(version, RecordKind.FREEZE, base + String.format(Locale.US, "%.1fs", f.lengthMs / 1000.0), text)
                diagnostics?.warn(TAG, String.format(Locale.US, "Main thread froze for %.1f s on %s", f.lengthMs / 1000.0, lastScreen))
            } else {
                store.write(version, RecordKind.FREEZE, base + "ongoing", text)
            }
        }
    }

    private fun start() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            if (!crashing) {
                crashing = true
                runCatching { writeJavaCrash(thread, error) }
            }
            previous?.uncaughtException(thread, error)
        }
        // Set now, not on the recorder's thread: an exit Android reports later is tied to this build by it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { activityManager().setProcessStateSummary(ExitFiler.summary(version, session).toByteArray()) }
        }
        startCheck()
        app.registerActivityLifecycleCallbacks(lifecycle)
        Thread(::work, "LumoraRecorder").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY + 1
        }.start()
    }

    /** Adds the app log's lines to the breadcrumbs, and Clear diagnostics to the recorder. */
    fun connect(log: DiagnosticsLog) {
        diagnostics = log
        log.breadcrumbs = { level, tag, message ->
            crumb(when (level) { DiagLevel.INFO -> 'I'; DiagLevel.WARN -> 'W'; DiagLevel.ERROR -> 'E' }, "[$tag] $message")
        }
        log.onClear = { clear() }
    }

    /** The screen on show, for every record. */
    fun screen(name: String) {
        lastScreen = name
        crumb('S', "screen $name")
    }

    /**
     * The crash-loop check, on the main thread inside [install], with no wait on any other thread:
     * it puts this start in `starts.bin` and reads the last starts' fates from the same small file
     * (CrashLoop). Only when the two earlier starts died in front within a minute without a Java
     * crash does it ask Android for its newest exit records (the list only, no trace), which is
     * rare. Its time is kept in the version's counts (start_check_*).
     */
    private fun startCheck() {
        val t0 = SystemClock.elapsedRealtimeNanos()
        val cpu0 = Debug.threadCpuTimeNanos()
        var readNanos = 0L
        var writeNanos = 0L
        var loop = false
        try {
            val earlier = startLog.begin(StartEntry.of(session, version, startWall, shortVersion))
            readNanos = startLog.lastReadNanos
            writeNanos = startLog.lastWriteNanos
            earlierStarts = earlier
            val open = ArrayList<StartEntry>(2)
            loop = when (CrashLoop.verdict(version.code, shortVersion, earlier, open)) {
                CrashLoop.LOOP -> true
                CrashLoop.ASK -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && askAndroid(open)
                else -> false
            }
        } catch (ignored: RuntimeException) {
            // A broken check never stops the app: the camera opens as usual.
        }
        _crashLoop.value = loop
        startCheckMicros = (SystemClock.elapsedRealtimeNanos() - t0) / NANOS_PER_MICRO
        // Where the time went, for the counts: the file's read and write, and this thread's own CPU (the rest is waiting).
        startCheckParts = mapOf(
            "start_check_read_us_max" to (readNanos / NANOS_PER_MICRO).toInt(),
            "start_check_write_us_max" to (writeNanos / NANOS_PER_MICRO).toInt(),
            "start_check_cpu_us_max" to ((Debug.threadCpuTimeNanos() - cpu0) / NANOS_PER_MICRO).toInt(),
        )
    }

    /** The rare path: Android's newest exit records (the list only, no trace) settle the starts in [open]. */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun askAndroid(open: List<StartEntry>): Boolean {
        startCheckAsked = true
        val fates = CrashLoop.fates(open, recentExits())
        startLog.markAll(fates)
        return CrashLoop.afterAsk(open, fates)
    }

    /** The "Lumora stopped" screen is on show. */
    fun crashLoopShown() {
        crumb('S', "crash-loop screen shown")
        startLog.mark(session, CrashLoop.SCREEN)
    }

    /** Try again on the "Lumora stopped" screen: the camera opens; another early crash shows the screen again. */
    fun tryAgain() {
        crumb('S', "crash-loop screen: try again")
        startLog.mark(session, CrashLoop.RETRY)
        _crashLoop.value = false
    }

    // ------------------------------------------------------------------ camera hooks (one line each)

    fun previewOpened() = stalls.previewOpened()

    fun previewClosed() = stalls.previewClosed()

    /** A frame drawn by the GPU filter (its GL thread). */
    fun previewDrawn() {
        firstFrame = true
        stalls.frame(gpu = true)
    }

    /** A frame's result from the camera. */
    fun cameraFrame() {
        firstFrame = true
        stalls.frame(gpu = false)
    }

    /** The shutter press: time the photo to its saved file (StallWatch). */
    fun captureStarted(): StallWatch.Capture = stalls.captureStarted()

    private fun crumb(level: Char, text: String) {
        val r = ring
        if (r != null) {
            r.add(SystemClock.uptimeMillis(), level, text.take(MAX_CRUMB))
        } else {
            synchronized(early) {
                early.addLast(Triple(SystemClock.uptimeMillis(), level, text.take(MAX_CRUMB)))
                if (early.size > BreadcrumbRing.SLOTS) early.removeFirst()
            }
        }
    }


    // ------------------------------------------------------------------ the recorder's own thread

    private fun work() {
        // First, so a crash in the first activity (before this thread gets further) still has its start on file.
        runCatching { ensureSession() }
        val path = if (startCheckAsked) "with Android's exit records" else "from starts.bin"
        crumb('I', "start check: %.2f ms, %s".format(Locale.US, startCheckMicros / MICROS_PER_MS, path))
        runCatching {
            store.bumpAll(version, mapOf("start_checks" to 1, "start_check_us_total" to startCheckMicros.toInt(), "start_check_asked_android" to if (startCheckAsked) 1 else 0))
            store.raise(version, if (startCheckAsked) "start_check_asked_us_max" else "start_check_file_us_max", startCheckMicros.toInt())
            if (!startCheckAsked) startCheckParts.forEach { (k, us) -> store.raise(version, k, us) }
            File(root, "starts.tsv").delete() // the older, longer marks file, now starts.bin
        }
        if (_crashLoop.value) crumb('W', "The last two starts of ${version.label} crashed within a minute: stopped screen")
        var survived = false
        val r = BreadcrumbRing.open(ringFile)
        synchronized(early) {
            early.forEach { (t, l, s) -> r.add(t, l, s) }
            early.clear()
            ring = r
        }
        r.heartbeat(SystemClock.uptimeMillis(), heartbeat())
        val main = object : MainThreadProbe {
            private val handler = Handler(Looper.getMainLooper())
            override fun post(r: Runnable) { handler.post(r) }
            override fun stack(): Array<StackTraceElement> = Looper.getMainLooper().thread.stackTrace
        }
        var dog = FreezeWatchdog(main, SystemClock::uptimeMillis, freezeSink)
        var filed = false
        var lastBeat = SystemClock.uptimeMillis()
        var lastDog = 0L
        var debugger = false
        while (true) {
            val now = SystemClock.uptimeMillis()
            // The system's records of earlier processes, after the first preview frame or 5 s (cold start stays as it was).
            if (!filed && (firstFrame || now - startUptime >= FILE_EXITS_AFTER_MS)) {
                filed = true
                fileExitsOnce()
                runCatching { settleEarlierStarts() }
            }
            if (!survived && (left || now - startUptime >= CrashLoop.WINDOW_MS)) {
                survived = true
                runCatching { startLog.mark(session, CrashLoop.SURVIVED) }
            }
            val front = started > 0
            if (Debug.isDebuggerConnected()) {
                debugger = true
            } else if (front) {
                if (debugger) {
                    debugger = false
                    dog = FreezeWatchdog(main, SystemClock::uptimeMillis, freezeSink)
                }
                if (now - lastDog >= dog.tickMs) {
                    lastDog = now
                    runCatching { dog.step() }
                }
            }
            runCatching { stalls.step() }
            if (now - lastBeat >= HEARTBEAT_MS) {
                lastBeat = now
                runCatching { r.heartbeat(now, heartbeat()) }
                runCatching { store.bumpAll(version, frames.drain()) }
            }
            try {
                // Out of sight nothing is drawn and Android reports a hang as an ANR, so the recorder only keeps time.
                wake.tryAcquire(if (front) TICK_MS else BACKGROUND_TICK_MS, TimeUnit.MILLISECONDS)
                wake.drainPermits()
            } catch (e: InterruptedException) {
                return
            }
        }
    }

    /** Puts this process's start on file once, from whichever thread gets there first (this one or a dying one). */
    private fun ensureSession() = synchronized(sessionLock) {
        if (!sessionWritten) {
            store.addSession(Session(session, pid, startWall, version, BuildConfig.BUILD_TYPE))
            sessionWritten = true
        }
    }

    /** Writes Android's fate for earlier starts that have none yet, so the next start reads it from the file alone. */
    private fun settleEarlierStarts() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val known = listOf(CrashLoop.JAVA, CrashLoop.SURVIVED, CrashLoop.SYSTEM_CRASH, CrashLoop.SYSTEM_OTHER)
        val open = earlierStarts.filter { e -> known.none { e.has(it) } }
        if (open.isNotEmpty()) startLog.markAll(CrashLoop.fates(open, recentExits()))
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun recentExits(): List<ExitRecord> =
        activityManager().getHistoricalProcessExitReasons(app.packageName, 0, RECENT_EXITS).map { info ->
            ExitRecord(
                info.pid, info.timestamp, reasonOf(info.reason), info.status, info.importance, info.pss, info.rss, null,
                info.processStateSummary?.let { String(it, Charsets.UTF_8) },
            ) { null }
        }

    private fun recordHeader(title: String, atWall: Long): String = buildString {
        appendLine("# $title")
        appendLine()
        appendLine("Version: ${version.label}, ${BuildConfig.BUILD_TYPE}")
        appendLine("When: ${ExitFiler.stamp(atWall)} UTC, ${(SystemClock.uptimeMillis() - startUptime) / 1000} s after the app started")
        appendLine("Screen: $lastScreen")
        appendLine("Device: ${deviceLine()}")
        appendLine("State now: ${runCatching { heartbeat() }.getOrDefault("(could not be read)")}")
        appendLine()
    }

    private fun stallSink() = object : StallSink {
        override fun previewStall(s: StallWatch.PreviewStall) {
            val at = startWall + (s.startUptimeMs - startUptime)
            val text = recordHeader("Preview stall: the viewfinder stopped", at) + Scrubber.clean(s.text()) + "\n" +
                BreadcrumbRing.format(BreadcrumbRing.read(ringFile))
            store.write(version, RecordKind.PREVIEW, "${ExitFiler.fileStamp(at)}_preview_pid${pid}_" + String.format(Locale.US, "%.1fs", s.lengthMs / 1000.0), text)
            diagnostics?.warn(TAG, String.format(Locale.US, "Preview stopped for %.1f s on %s", s.lengthMs / 1000.0, lastScreen))
        }

        override fun previewGapCounted(ms: Long) {
            store.bump(version, if (ms < 2_000) "preview_stall_500_2000" else "preview_stall_2000_plus")
        }

        override fun slowCapture(c: StallWatch.SlowCapture) {
            val at = startWall + (c.startUptimeMs - startUptime)
            val text = recordHeader("Slow photo: over 3 times its budget", at) + Scrubber.clean(c.text()) + "\n" +
                BreadcrumbRing.format(BreadcrumbRing.read(ringFile))
            store.write(version, RecordKind.CAPTURE, "${ExitFiler.fileStamp(at)}_capture_pid${pid}_" + String.format(Locale.US, "%.1fs", c.totalMs / 1000.0), text)
            store.bump(version, "slow_captures")
            diagnostics?.warn(TAG, String.format(Locale.US, "Photo took %.1f s (%s), over 3 times its budget", c.totalMs / 1000.0, c.kind))
        }
    }

    /** The app's own busy threads (their top frames are in com.presetcam), for a slow photo's samples. */
    private fun busyStacks(): Map<String, List<StackTraceElement>> {
        val out = linkedMapOf("main" to Looper.getMainLooper().thread.stackTrace.toList())
        Thread.getAllStackTraces().entries
            .filter { (t, st) -> t.name !in OWN_THREADS && t !== Looper.getMainLooper().thread && st.take(APP_FRAME_DEPTH).any { it.className.startsWith("com.presetcam") } }
            .sortedBy { it.key.name }
            .take(MAX_BUSY_THREADS)
            .forEach { (t, st) -> out["${t.name} ${t.state}"] = st.toList() }
        return out
    }


    /** Files the earlier processes' exits once: from the recorder's thread, or sooner if an export asks. */
    private fun fileExitsOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        synchronized(exitLock) {
            if (exitsFiled) return
            exitsFiled = true
            runCatching { fileExits() }
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun fileExits() {
        val infos = activityManager().getHistoricalProcessExitReasons(app.packageName, 0, 0)
        val exits = infos.filter { it.pid != pid }.map { info ->
            ExitRecord(
                pid = info.pid,
                timestamp = info.timestamp,
                reason = reasonOf(info.reason),
                status = info.status,
                importance = info.importance,
                pssKb = info.pss,
                rssKb = info.rss,
                description = info.description,
                summary = info.processStateSummary?.let { String(it, Charsets.UTF_8) },
                trace = { readTrace(info) },
            )
        }
        val context = object : ExitContext {
            override fun ring(sessionId: String?): RingSnapshot? = sessionId?.let { BreadcrumbRing.read(File(root, "ring-$it.bin")) }
            override val device: String get() = deviceLine()
        }
        val filed = ExitFiler(store, context).fileAll(exits)
        store.bump(version, RecordStore.EXIT_READS)
        filed.filter { it.file != null }.forEach { diagnostics?.warn(TAG, "Recorded an earlier ${it.reason.label} of ${it.version.label}") }
        // Keep this session's ring and the newest few others (an exit not yet reported may need them).
        root.listFiles { f -> f.name.startsWith("ring-") && f.name.endsWith(".bin") && f != ringFile }.orEmpty()
            .sortedByDescending { it.lastModified() }.drop(KEEP_RINGS).forEach { it.delete() }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readTrace(info: ApplicationExitInfo): ByteArray? = try {
        info.traceInputStream?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            while (out.size() < MAX_TRACE_BYTES) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    } catch (ignored: IOException) {
        null
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun reasonOf(r: Int): ExitReason = when (r) {
        ApplicationExitInfo.REASON_CRASH -> ExitReason.CRASH
        ApplicationExitInfo.REASON_CRASH_NATIVE -> ExitReason.CRASH_NATIVE
        ApplicationExitInfo.REASON_ANR -> ExitReason.ANR
        ApplicationExitInfo.REASON_LOW_MEMORY -> ExitReason.LOW_MEMORY
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> ExitReason.EXCESSIVE_RESOURCE_USAGE
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> ExitReason.INITIALIZATION_FAILURE
        ApplicationExitInfo.REASON_SIGNALED -> ExitReason.SIGNALED
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> ExitReason.DEPENDENCY_DIED
        ApplicationExitInfo.REASON_EXIT_SELF -> ExitReason.EXIT_SELF
        ApplicationExitInfo.REASON_USER_REQUESTED -> ExitReason.USER_REQUESTED
        ApplicationExitInfo.REASON_USER_STOPPED -> ExitReason.USER_STOPPED
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> ExitReason.PERMISSION_CHANGE
        ApplicationExitInfo.REASON_OTHER -> ExitReason.OTHER
        else -> when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && r == ApplicationExitInfo.REASON_FREEZER -> ExitReason.FREEZER
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && r == ApplicationExitInfo.REASON_PACKAGE_UPDATED -> ExitReason.PACKAGE_UPDATED
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && r == ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> ExitReason.PACKAGE_STATE_CHANGE
            else -> ExitReason.UNKNOWN
        }
    }

    // ------------------------------------------------------------------ Java crashes

    private fun writeJavaCrash(thread: Thread, error: Throwable) {
        val now = System.currentTimeMillis()
        runCatching { ensureSession() }
        if (SystemClock.uptimeMillis() - startUptime < CrashLoop.WINDOW_MS) startLog.mark(session, CrashLoop.JAVA)
        val text = buildString(16 * 1024) {
            append(recordHeader("Crash (Java/Kotlin) on thread \"${thread.name}\"", now))
            appendLine("## Exception")
            appendLine(Scrubber.clean(error.stackTraceToString().trimEnd()))
            appendLine()
            appendLine("## Other threads")
            Thread.getAllStackTraces().entries.filter { it.key != thread }.sortedBy { it.key.name }.take(MAX_THREADS).forEach { (t, frames) ->
                appendLine("\"${t.name}\" ${t.state}")
                frames.take(MAX_FRAMES).forEach { appendLine("\tat $it") }
            }
            appendLine()
            append(BreadcrumbRing.format(BreadcrumbRing.read(ringFile)))
        }
        store.write(version, RecordKind.CRASH, "${ExitFiler.fileStamp(now)}_java_pid${pid}_", text)
    }

    // ------------------------------------------------------------------ state, device, export

    private fun activityManager(): ActivityManager = app.getSystemService(ActivityManager::class.java)

    /** Memory, heat, battery and the screen: one line, every 15 s into the ring. */
    private fun heartbeat(): String {
        val rt = Runtime.getRuntime()
        val mi = ActivityManager.MemoryInfo().also { activityManager().getMemoryInfo(it) }
        val me = ActivityManager.RunningAppProcessInfo().also { ActivityManager.getMyMemoryState(it) }
        val thermal = runCatching { app.getSystemService(PowerManager::class.java).currentThermalStatus }.getOrDefault(-1)
        val battery = app.getSystemService(BatteryManager::class.java)
        val level = runCatching { battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) }.getOrDefault(-1)
        val charging = runCatching { battery.isCharging }.getOrDefault(false)
        val mb = 1024 * 1024
        return String.format(
            Locale.US,
            "Java heap %d of %d MB, native heap %d MB, phone memory free %d of %d MB (low: %s, threshold %d MB), thermal %s, " +
                "battery %d%%%s, %s, screen %s",
            (rt.totalMemory() - rt.freeMemory()) / mb, rt.maxMemory() / mb, Debug.getNativeHeapAllocatedSize() / mb,
            mi.availMem / mb, mi.totalMem / mb, if (mi.lowMemory) "yes" else "no", mi.threshold / mb, thermalName(thermal),
            level, if (charging) " charging" else "", ExitFiler.importance(me.importance), lastScreen,
        )
    }

    private fun thermalName(s: Int): String = when (s) {
        PowerManager.THERMAL_STATUS_NONE -> "none"
        PowerManager.THERMAL_STATUS_LIGHT -> "light"
        PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutdown"
        else -> "unknown"
    }

    private fun deviceLine(): String =
        "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}, build ${Build.DISPLAY}"

    private fun deviceText(): String {
        val mi = ActivityManager.MemoryInfo().also { activityManager().getMemoryInfo(it) }
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE
        return listOf(
            "Phone: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), SoC $soc",
            "Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}, build ${Build.DISPLAY}",
            "Fingerprint: ${Build.FINGERPRINT}",
            "Memory: ${mi.totalMem / (1024 * 1024)} MB",
            "Free storage for the app: ${app.filesDir.usableSpace / (1024 * 1024)} MB",
            "App now: ${version.label}, ${BuildConfig.BUILD_TYPE}",
        ).joinToString("\n")
    }

    private fun limits(): List<String> = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R ->
            listOf("Android ${Build.VERSION.RELEASE}: Android reports native crashes and ANRs to apps only from Android 11, so only Java crashes and freezes are here.")
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
            listOf("Android ${Build.VERSION.RELEASE}: native crashes are recorded without their tombstone (Android keeps it for apps from Android 12).")
        else ->
            listOf("Android ${Build.VERSION.RELEASE}: Java crashes, native crashes with tombstones, ANRs with traces, freezes and system kills are all recorded.")
    }

    private fun exporter(): DiagnosticsExporter {
        val logDir = File(app.filesDir, "diagnostics")
        val tests = File(app.getExternalFilesDir(null) ?: app.filesDir, "probe/fulltest")
        return DiagnosticsExporter(store, listOf(File(logDir, "events.1.log"), File(logDir, "events.log")), tests, deviceText(), limits())
    }

    /** There is not room for the export: about [neededBytes] with a margin, [freeBytes] free. */
    class NotEnoughSpace(val neededBytes: Long, val freeBytes: Long) : IOException("Not enough free space for the export")

    /**
     * Builds the Export diagnostics zip in the share folder, off the main thread. Only the newest
     * export is kept. Checks the free space first ([NotEnoughSpace]); [progress] hears bytes done of
     * the estimate, and [cancelled] true stops it with DiagnosticsExporter.Cancelled and no file left.
     */
    fun export(progress: ((Long, Long) -> Unit)? = null, cancelled: () -> Boolean = { false }): Pair<File, DiagnosticsExporter.Summary> {
        fileExitsOnce()
        val share = File(app.cacheDir, "share").also { it.mkdirs() }
        share.listFiles { f -> f.name.startsWith(EXPORT_PREFIX) }?.forEach { it.delete() }
        val ex = exporter()
        val needed = ex.estimate() + SPACE_MARGIN_BYTES
        val free = share.usableSpace
        if (free < needed) throw NotEnoughSpace(needed, free)
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())
        val out = File(share, "$EXPORT_PREFIX$stamp.zip")
        val summary = ex.export(out, System.currentTimeMillis(), progress, cancelled)
        return out to summary
    }

    /** This version's records, counts and log into [dir], for a self-test run's exports. */
    fun copyVersionInto(dir: File) {
        fileExitsOnce()
        runCatching { exporter().copyVersion(dir, version) }
    }

    fun clear() {
        store.clear()
    }

    companion object {
        /** The running app's recorder, once installed (the self-test export and the camera hooks reach it here). */
        @Volatile var current: CrashRecorder? = null
            private set

        /** The first line of Application.onCreate; later calls return the same recorder. */
        fun install(app: Application): CrashRecorder = current ?: synchronized(this) {
            current ?: CrashRecorder(app).also {
                current = it
                it.start()
            }
        }

        const val EXPORT_PREFIX = "Lumora-diagnostics_"
        private const val TAG = "Recorder"
        private const val MAX_CRUMB = 240
        private const val HEARTBEAT_MS = 15_000L
        private const val FILE_EXITS_AFTER_MS = 5_000L
        private const val NANOS_PER_MICRO = 1_000L
        private const val MICROS_PER_MS = 1_000.0
        private const val SPACE_MARGIN_BYTES = 32L * 1024 * 1024
        private const val RECENT_EXITS = 8
        private const val TICK_MS = 250L
        private const val BACKGROUND_TICK_MS = 1_000L
        private const val NANOS_PER_MS = 1_000_000.0
        private const val APP_FRAME_DEPTH = 15
        private const val MAX_BUSY_THREADS = 8
        private val OWN_THREADS = setOf("LumoraRecorder", "LumoraRecFrames")
        private const val KEEP_RINGS = 8
        private const val MAX_TRACE_BYTES = 4 * 1024 * 1024
        private const val MAX_THREADS = 200
        private const val MAX_FRAMES = 64
    }
}
