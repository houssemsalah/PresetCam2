package com.presetcam.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import com.presetcam.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** How serious a diagnostics entry is. ERROR entries keep their full stack trace on disk. */
enum class DiagLevel { INFO, WARN, ERROR }

/** Counts shown in Settings next to the export buttons. */
data class DiagnosticsCounts(val errors: Int = 0, val crashes: Int = 0)

/**
 * On-device log so bugs found on the phone can be handed to a person or an AI assistant
 * without adb. Everything is kept in app storage and survives restarts:
 *  - every event (camera binds, captures, fallbacks, failures) in a rotating timeline file;
 *  - every error with its full stack trace in a rotating error file;
 *  - every uncaught crash.
 * Nothing leaves the phone unless the user exports or shares the report.
 */
class DiagnosticsLog(context: Context) {

    private val dir: File = File(context.filesDir, "diagnostics")
    private val eventsFile: File = File(dir, "events.log")
    private val errorsFile: File = File(dir, "errors.log")
    private val crashFile: File = File(dir, "crashes.txt")
    private val writer: ExecutorService = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "PresetCamDiagnostics") }
    private val state: MutableMap<String, String> = ConcurrentHashMap()

    private val _counts = MutableStateFlow(DiagnosticsCounts())
    val counts: StateFlow<DiagnosticsCounts> = _counts.asStateFlow()

    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            writeCrash(thread, error)
            previous?.uncaughtException(thread, error)
        }
        writer.execute {
            _counts.value = DiagnosticsCounts(
                errors = countEntries(errorsFile) + countEntries(rotated(errorsFile)),
                crashes = countEntries(crashFile),
            )
        }
        event(TAG, "=== App start: Lumora ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE}) ===")
    }

    /** Timeline entry; with an [error] it is recorded as an error with its stack trace. */
    fun event(tag: String, message: String, error: Throwable? = null) {
        log(if (error != null) DiagLevel.ERROR else DiagLevel.INFO, tag, message, error)
    }

    /** Something degraded but the app carried on (a fallback, a skipped step). */
    fun warn(tag: String, message: String) = log(DiagLevel.WARN, tag, message, null)

    /** A failure the user saw or that broke a feature, with or without an exception. */
    fun error(tag: String, message: String, error: Throwable? = null) = log(DiagLevel.ERROR, tag, message, error)

    /**
     * Latest app state included in reports (current preset, settings, active session).
     * Only the newest value per [key] is kept.
     */
    fun setState(key: String, value: String) {
        state[key] = value
    }

    /** Told of every line as it is logged (the self-test keeps warnings, errors and stage timings per case). */
    @Volatile
    var listener: ((DiagLevel, String) -> Unit)? = null

    /** Told of every line as well, for the crash recorder's crash-safe list of recent actions (level, tag, message). */
    @Volatile
    var breadcrumbs: ((DiagLevel, String, String) -> Unit)? = null

    /** Run when the user clears the log, so the crash recorder's records go with it. */
    @Volatile
    var onClear: (() -> Unit)? = null

    private fun log(level: DiagLevel, tag: String, message: String, error: Throwable?) {
        val summary = error?.let { " | ${it.javaClass.name}: ${it.message.orEmpty()}" }.orEmpty()
        listener?.let { l -> runCatching { l(level, "[$tag] $message$summary") } }
        breadcrumbs?.let { b -> runCatching { b(level, tag, message + summary) } }
        val line = "${stamp()} ${level.name.padEnd(LEVEL_WIDTH)} [$tag] $message$summary"
        when (level) {
            DiagLevel.INFO -> Log.i(tag, message, error)
            DiagLevel.WARN -> Log.w(tag, message, error)
            DiagLevel.ERROR -> Log.e(tag, message, error)
        }
        val errorEntry = if (level == DiagLevel.ERROR) {
            buildString {
                appendLine("$ENTRY_MARKER$line")
                error?.let { appendLine(stackTrace(it)) }
            }
        } else {
            null
        }
        if (errorEntry != null) _counts.update { it.copy(errors = it.errors + 1) }
        writer.execute {
            append(eventsFile, line + "\n")
            errorEntry?.let { append(errorsFile, it) }
        }
    }

    /**
     * A plain-text report written for an AI assistant (or a developer): what the app is, the
     * device, the current state, then errors, crashes and the event timeline, newest last.
     * @param maxChars trims the oldest timeline lines first when sharing as text.
     */
    fun report(maxChars: Int = Int.MAX_VALUE): String {
        flush()
        val header = buildString {
            appendLine("# Lumora diagnostics report")
            appendLine()
            appendLine("How to use: paste this whole report into an AI assistant and describe what you did, what you expected and what happened.")
            appendLine()
            appendLine("## About the app")
            appendLine("Lumora is a native Android camera app: Kotlin, Jetpack Compose (Material 3), CameraX 1.7.0 with Camera2 interop")
            appendLine("(manual ISO/shutter/WB/focus, tone curves, physical-lens lock), CameraX Extensions (Night/Bokeh), Ultra HDR JPEG,")
            appendLine("an OpenGL ES filter (saturation, B&W, grain) as a CameraX effect on preview/video and a GPU pass on saved photos.")
            appendLine("Log levels: INFO = normal step, WARN = fallback used, ERROR = something failed (stack trace below).")
            appendLine()
            appendLine("## Environment")
            appendLine("App: ${BuildConfig.APPLICATION_ID} ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), SoC ${socName()}")
            appendLine("Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}, build ${Build.DISPLAY}")
            appendLine("Generated: ${stamp()}")
            val c = counts.value
            appendLine("Saved: ${c.errors} errors, ${c.crashes} crashes (since the log was last cleared)")
            appendLine()
            appendLine("## Current state")
            if (state.isEmpty()) appendLine("(not captured yet)")
            state.toSortedMap().forEach { (key, value) ->
                appendLine("### $key")
                appendLine(value)
            }
            appendLine()
            appendLine("## Errors (oldest first)")
            appendLine((readOrNote(rotated(errorsFile)) + readOrNote(errorsFile)).ifBlank { "none recorded" })
            appendLine()
            appendLine("## Crashes (oldest first)")
            appendLine(readOrNote(crashFile).ifBlank { "none recorded" })
            appendLine()
            appendLine("## Event timeline (oldest first)")
        }
        val timeline = (readOrNote(rotated(eventsFile)) + readOrNote(eventsFile)).lines()
        val budget = (maxChars - header.length - TRIM_NOTE.length).coerceAtLeast(0)
        val kept = ArrayDeque<String>()
        var used = 0
        for (line in timeline.asReversed()) {
            if (used + line.length + 1 > budget) break
            kept.addFirst(line)
            used += line.length + 1
        }
        return buildString {
            append(header)
            if (kept.size < timeline.size) appendLine(TRIM_NOTE)
            kept.forEach { appendLine(it) }
        }.take(maxChars)
    }

    /** Deletes saved events, errors and crashes. */
    fun clear() {
        writer.execute {
            listOf(eventsFile, rotated(eventsFile), errorsFile, rotated(errorsFile), crashFile).forEach { if (it.exists()) it.delete() }
        }
        _counts.value = DiagnosticsCounts()
        onClear?.let { c -> writer.execute { runCatching { c() } } }
        event(TAG, "Diagnostics log cleared")
    }

    /** Waits for queued writes so a report includes everything logged so far. */
    private fun flush() {
        try {
            writer.submit { }.get()
        } catch (e: java.util.concurrent.ExecutionException) {
            Log.w(TAG, "Diagnostics flush failed", e)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun append(file: File, text: String) {
        try {
            dir.mkdirs()
            if (file.exists() && file.length() > MAX_FILE_BYTES) {
                val old = rotated(file)
                if (old.exists()) old.delete()
                file.renameTo(old)
            }
            file.appendText(text)
        } catch (e: IOException) {
            Log.e(TAG, "Could not write ${file.name}", e)
        }
    }

    private fun writeCrash(thread: Thread, error: Throwable) {
        // Runs while the process is dying: write synchronously.
        try {
            dir.mkdirs()
            val entry = "$ENTRY_MARKER${stamp()} CRASH on thread ${thread.name}\n${stackTrace(error)}\n"
            val existing = if (crashFile.exists()) crashFile.readText().takeLast(MAX_CRASH_CHARS) else ""
            crashFile.writeText(existing + entry)
            eventsFile.appendText("${stamp()} ${"ERROR".padEnd(LEVEL_WIDTH)} [Crash] ${error.javaClass.name}: ${error.message.orEmpty()}\n")
        } catch (e: IOException) {
            Log.e(TAG, "Could not persist crash", e)
        }
    }

    private fun countEntries(file: File): Int = try {
        if (file.exists()) file.useLines { lines -> lines.count { it.startsWith(ENTRY_MARKER) } } else 0
    } catch (e: IOException) {
        0
    }

    private fun readOrNote(file: File): String = try {
        if (file.exists()) file.readText() else ""
    } catch (e: IOException) {
        "(could not read ${file.name}: ${e.message.orEmpty()})\n"
    }

    private fun rotated(file: File): File = File(file.parentFile, file.nameWithoutExtension + ".1." + file.extension)

    private fun stackTrace(error: Throwable): String = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString().trimEnd()

    private fun socName(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    private companion object {
        const val TAG = "PresetCamDiag"
        const val MAX_CRASH_CHARS = 120_000
        const val MAX_FILE_BYTES = 256 * 1024L
        const val LEVEL_WIDTH = 5
        const val ENTRY_MARKER = "### "
        const val TRIM_NOTE = "(older timeline lines left out to fit; save the report as a file for everything)"
    }
}
