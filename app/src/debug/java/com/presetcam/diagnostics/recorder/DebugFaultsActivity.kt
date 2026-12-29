package com.presetcam.diagnostics.recorder

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.view.WindowManager
import com.presetcam.PresetCamApp
import java.io.File

/**
 * Debug builds only. Starts one fault so the crash recorder's check can see where it is filed:
 *
 *   am start -n <package>/com.presetcam.diagnostics.recorder.DebugFaultsActivity --es fault <kind>
 *
 * - `java`: an uncaught exception on the main thread whose message holds a photo path and a
 *   place, which the export must not contain;
 * - `native`: SIGSEGV to the app itself (the debuggerd tombstone path, as a native library's crash);
 * - `freeze`: the main thread blocked for 4 s (a freeze, not an ANR: no input is waiting);
 * - `anr`: blocked for 30 s; an ANR once the check sends a key while it is blocked;
 * - `export`: the Export diagnostics zip, copied to files/recorder-check.zip, then
 *   files/recorder-check.done;
 * - `plant-start-crash`: the next 2 starts crash as the main screen opens (DebugStartCrashProvider),
 *   so the third shows the "Lumora stopped" screen.
 *
 * `--es token <id>` makes the fault one-shot: after a native crash Android may keep this activity on
 * top of the task and recreate it, with the same intent, when the app is next opened (hub run
 * 52505500615: the native fault fired twice and the app was gone after its next start). A token
 * already used is not fired again; the activity only closes.
 */
class DebugFaultsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val recorder = (application as PresetCamApp).container.crashRecorder
        val token = intent.getStringExtra("token")
        if (token != null) {
            val used = getSharedPreferences(PREFS, MODE_PRIVATE)
            if (used.getString(LAST_TOKEN, null) == token) {
                finish()
                return
            }
            markUsed(token)
        }
        when (intent.getStringExtra("fault")) {
            "java" -> {
                recorder.screen("debug-faults")
                throw IllegalStateException(
                    "Recorder check: forced crash while saving /storage/emulated/0/DCIM/Camera/PRIVATE_0001.jpg at 36.80650, 10.18150",
                )
            }
            "native" -> Os.kill(Os.getpid(), OsConstants.SIGSEGV)
            "freeze" -> {
                SystemClock.sleep(FREEZE_MS)
                finish()
            }
            "anr" -> SystemClock.sleep(ANR_MS)
            "export" -> {
                val done = File(filesDir, "recorder-check.done").also { it.delete() }
                val step = File(filesDir, "recorder-check.step")
                // As the Export diagnostics dialog does: the screen stays on while the zip is packed.
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                step.writeText("export: started\n")
                Thread({
                    val ok = runCatching {
                        val (zip, _) = recorder.export(progress = { d, t -> step.writeText("export: $d of $t\n") })
                        step.appendText("export: zip ${zip.length()} bytes\n")
                        zip.copyTo(File(filesDir, "recorder-check.zip"), overwrite = true)
                    }
                    done.writeText(ok.exceptionOrNull()?.toString() ?: "ok")
                    runOnUiThread { finish() }
                }, "RecorderCheckExport").start()
                // If the export has not ended in 20 s, every thread's stack, again every 20 s, for the check's log.
                Thread({
                    val stacks = File(filesDir, "recorder-check.stacks").also { it.delete() }
                    while (!done.exists()) {
                        SystemClock.sleep(STACKS_AFTER_MS)
                        if (done.exists()) break
                        stacks.writeText(
                            Thread.getAllStackTraces().entries.sortedBy { it.key.name }.joinToString("\n") { (t, frames) ->
                                "\"${t.name}\" ${t.state}\n" + frames.take(STACK_FRAMES).joinToString("") { "\tat $it\n" }
                            },
                        )
                    }
                }, "RecorderCheckStacks").apply { isDaemon = true }.start()
            }
            "plant-start-crash" -> {
                File(filesDir, DebugStartCrashProvider.FILE).writeText("2")
                finish()
            }
            else -> finish()
        }
    }

    // Written to disk before the fault, which may end the process at once, so not apply().
    @SuppressLint("ApplySharedPref")
    private fun markUsed(token: String) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(LAST_TOKEN, token).commit()
    }

    private companion object {
        const val PREFS = "debug-faults"
        const val LAST_TOKEN = "last-token"
        const val FREEZE_MS = 4_000L
        const val ANR_MS = 30_000L
        const val STACKS_AFTER_MS = 20_000L
        const val STACK_FRAMES = 40
    }
}
