package com.tevish.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.tevish.R
import com.tevish.ui.MainActivity

/**
 * Foreground service for continuous assistive perception (Phase 3).
 *
 * Keeps the camera and AI detection pipeline running when:
 *   - The phone screen is turned off
 *   - The phone is in pocket mode (facing outward)
 *
 * Key components:
 *   - Ongoing Foreground Notification (Android 8.0+)
 *   - Partial WakeLock to prevent CPU sleep during continuous assistance
 *   - Clean lifecycle release when stopped
 */
class DetectionForegroundService : Service() {

    companion object {
        private const val TAG = "DetectionService"
        const val CHANNEL_ID = "tevish_continuous_perception"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.tevish.action.START_SERVICE"
        const val ACTION_STOP = "com.tevish.action.STOP_SERVICE"
        const val ACTION_TOGGLE_PAUSE = "com.tevish.action.TOGGLE_PAUSE"

        var isRunning: Boolean = false
            private set
    }

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
        Log.i(TAG, "Detection foreground service initialized")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                Log.i(TAG, "Stopping foreground service requested")
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                Log.i(TAG, "Toggling perception pause from notification")
                // Toggle pause state
            }
            else -> {
                try {
                    val notification = buildForegroundNotification()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                    isRunning = true
                    Log.i(TAG, "Perception foreground service running")
                } catch (e: Exception) {
                    Log.w(TAG, "Foreground service start postponed: ${e.message}")
                }
            }
        }
        return START_STICKY
    }

    private fun buildForegroundNotification(): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DetectionForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Active — Monitoring your surroundings")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "Stop Assistance", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TEVISH Assistive Perception",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows ongoing perception status when TEVISH is running in the background"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "TEVISH:DetectionWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(60 * 60 * 1000L) // 1-hour max timeout safety
        }
        Log.d(TAG, "Partial WakeLock acquired")
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
                Log.d(TAG, "WakeLock released")
            }
        }
        wakeLock = null
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseWakeLock()
        isRunning = false
        Log.i(TAG, "Detection foreground service stopped")
    }
}
