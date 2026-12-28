package com.mlmove.app.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mlmove.app.MainActivity
import com.mlmove.app.R

class Notifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        val ok = NotificationChannel(CHANNEL_OK, "Sync success", NotificationManager.IMPORTANCE_LOW)
        val error = NotificationChannel(CHANNEL_ERROR, "Sync errors", NotificationManager.IMPORTANCE_HIGH)
        manager.createNotificationChannel(ok)
        manager.createNotificationChannel(error)
    }

    fun notifySuccess(date: String, count: Long, path: String, enabled: Boolean) {
        if (!enabled || !canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_OK)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("MLmove saved")
            .setContentText("$date · $count points · $path")
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFY_OK, notification)
    }

    fun notifyError(message: String, enabled: Boolean) {
        if (!enabled || !canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ERROR)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("MLmove sync failed")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(NOTIFY_ERROR, notification)
    }

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        const val CHANNEL_OK = "sync_ok"
        const val CHANNEL_ERROR = "sync_error"
        private const val NOTIFY_OK = 1001
        private const val NOTIFY_ERROR = 1002
    }
}
