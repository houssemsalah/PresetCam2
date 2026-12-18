package com.presetcam.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * A small on-device log so bugs found on the phone can be sent back without adb: the last
 * [MAX_EVENTS] camera events in memory plus every uncaught crash persisted to app storage.
 * Nothing leaves the phone unless the user exports it from Settings.
 */
class DiagnosticsLog(context: Context) {

    private val crashFile: File = File(context.filesDir, "diagnostics/crashes.txt")
    private val events: ArrayDeque<String> = ArrayDeque()
    private val lock = Any()

    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            writeCrash(thread, error)
            previous?.uncaughtException(thread, error)
        }
    }

    fun event(tag: String, message: String, error: Throwable? = null) {
        val line = "${stamp()} [$tag] $message" + (error?.let { " — ${it.javaClass.simpleName}: ${it.message.orEmpty()}" } ?: "")
        if (error != null) Log.w(tag, message, error) else Log.i(tag, message)
        synchronized(lock) {
            events.addLast(line)
            while (events.size > MAX_EVENTS) events.removeFirst()
        }
    }

    fun report(): String = buildString {
        appendLine("PresetCam diagnostics")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}")
        appendLine("Generated: ${stamp()}")
        appendLine()
        appendLine("== Recent camera events ==")
        synchronized(lock) { events.forEach { appendLine(it) } }
        appendLine()
        appendLine("== Crashes ==")
        val crashes = try {
            if (crashFile.exists()) crashFile.readText() else ""
        } catch (e: IOException) {
            "could not read crash log: ${e.message.orEmpty()}"
        }
        appendLine(crashes.ifBlank { "none recorded" })
    }

    fun clearCrashes() {
        if (crashFile.exists()) crashFile.delete()
    }

    private fun writeCrash(thread: Thread, error: Throwable) {
        try {
            crashFile.parentFile?.mkdirs()
            val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
            val existing = if (crashFile.exists()) crashFile.readText().takeLast(MAX_CRASH_CHARS) else ""
            crashFile.writeText(existing + "\n${stamp()} on ${thread.name}\n$trace")
        } catch (e: IOException) {
            Log.e(TAG, "Could not persist crash", e)
        }
    }

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    private companion object {
        const val TAG = "PresetCamDiag"
        const val MAX_EVENTS = 300
        const val MAX_CRASH_CHARS = 60_000
    }
}
