package com.yourname.rorak.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.yourname.rorak.R

object NotificationUtils {

    private const val CHANNEL_ID = "rorak_service_channel"
    private const val CHANNEL_NAME = "RORAK Service"

    // ------------------------------------------------------
    // Create Notification Channel (Android 8+)
    // ------------------------------------------------------
    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
                    as NotificationManager

            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            )

            manager.createNotificationChannel(channel)
        }
    }

    // ------------------------------------------------------
    // Foreground Service Notification
    // ------------------------------------------------------
    fun buildServiceNotification(context: Context, status: String): Notification {

        // Must call channel creator first
        ensureChannel(context)

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("RORAK Running")
            .setContentText(status)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
    }
}
