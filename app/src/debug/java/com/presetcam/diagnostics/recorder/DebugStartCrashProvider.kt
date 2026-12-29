package com.presetcam.diagnostics.recorder

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import java.io.File

/**
 * Debug builds only. Not a provider of anything: it is the one hook that runs in every start before
 * Application.onCreate, so a planted start crash needs no line in the app's own code. While
 * files/[FILE] holds a count above 0, the main screen's creation throws (and counts down), the way
 * a broken camera start would; the crash recorder's check plants 2 and expects the third start to
 * show the "Lumora stopped" screen.
 */
class DebugStartCrashProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application ?: return true
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity.javaClass.name != "com.presetcam.MainActivity") return
                val f = File(activity.filesDir, FILE)
                val left = runCatching { f.readText().trim().toInt() }.getOrDefault(0)
                if (left <= 0) return
                f.writeText((left - 1).toString())
                throw IllegalStateException("Recorder check: planted start crash, ${left - 1} more to come")
            }

            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        return true
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        const val FILE = "recorder-start-crash"
    }
}
