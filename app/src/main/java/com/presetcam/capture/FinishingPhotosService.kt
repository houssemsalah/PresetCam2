package com.presetcam.capture

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.presetcam.R
import com.presetcam.domain.capture.FinishingHold

/**
 * R-051: a short foreground service held while photos finish behind the shutter. The work itself
 * stays in the app's capture queue; this only tells Android the app is busy, so leaving the app
 * mid-merge no longer risks the photo. Android ends a short service after about three minutes;
 * a Night merge takes seconds.
 */
class FinishingPhotosService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pending = intent?.getIntExtra(EXTRA_PENDING, 1) ?: 1
        ensureChannel(this)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(FinishingHold.text(pending))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(0, 0, true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE else 0
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        } catch (e: IllegalStateException) {
            // Android 12+ refuses a foreground start once the app is in the background: no hold.
            stopSelf()
        }
        return START_NOT_STICKY
    }

    /** The short-service time ran out: the photos keep finishing, only the hold ends. */
    override fun onTimeout(startId: Int) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID = "finishing_photos"
        private const val NOTIFICATION_ID = 51
        private const val EXTRA_PENDING = "pending"

        /** Starts or updates the hold. False when Android refused it (the app was already in the background). */
        fun hold(context: Context, pending: Int): Boolean = try {
            context.startService(Intent(context, FinishingPhotosService::class.java).putExtra(EXTRA_PENDING, pending))
            true
        } catch (e: IllegalStateException) {
            false
        } catch (e: SecurityException) {
            false
        }

        fun release(context: Context) {
            context.stopService(Intent(context, FinishingPhotosService::class.java))
        }

        private fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Finishing photos", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shown while a photo is still being processed"
                    setShowBadge(false)
                },
            )
        }
    }
}
