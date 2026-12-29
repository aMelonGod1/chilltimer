package com.chilltimer.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.chilltimer.MainActivity
import com.chilltimer.R

object NotificationHelper {
    const val CHANNEL_REMINDERS = "chilltimer_reminders"
    const val CHANNEL_FIRING = "chilltimer_firing"
    const val CHANNEL_STATUS = "chilltimer_status"

    const val NOTIF_ID_FOREGROUND = 1001
    const val NOTIF_ID_REMINDER = 1002
    const val NOTIF_ID_STATUS = 1003

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Pre-Fire Aim Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Reminds you to aim your phone at the AC before scheduled shutoff."
        }

        val firingChannel = NotificationChannel(
            CHANNEL_FIRING,
            "IR Transmission Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shown briefly while ChillTimer sends the IR burst to your AC."
        }

        val statusChannel = NotificationChannel(
            CHANNEL_STATUS,
            "AC Command Results",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Confirms when a scheduled AC shutoff or command was transmitted."
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(firingChannel)
        manager.createNotificationChannel(statusChannel)
    }

    fun buildForegroundTransmittingNotification(
        context: Context,
        label: String,
        burstCount: Int,
    ): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_FIRING)
            .setSmallIcon(R.drawable.ic_stat_chilltimer)
            .setContentTitle("Sending AC IR signal…")
            .setContentText("$label (${burstCount}x burst)")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
    }

    fun notifyPreFireReminder(
        context: Context,
        label: String,
        minutesRemaining: Int,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val mins = minutesRemaining.coerceAtLeast(1)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_chilltimer)
            .setContentTitle("Aim phone at AC in $mins min")
            .setContentText("Scheduled \"$label\" will fire shortly.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_REMINDER, notification)
    }

    fun notifyTransmitResult(
        context: Context,
        label: String,
        success: Boolean,
        detail: String,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val title = if (success) "AC signal sent: $label" else "AC signal failed: $label"
        val notification = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_chilltimer)
            .setContentTitle(title)
            .setContentText(detail)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_STATUS, notification)
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            9000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
