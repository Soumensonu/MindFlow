package com.example.data.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * BroadcastReceiver fired by AlarmManager to display a node reminder notification.
 * Tapping the notification opens the target MindFlow map directly via its deep link URI.
 */
class NodeReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val mapId = intent.getLongExtra(NodeReminderScheduler.EXTRA_MAP_ID, -1L)
        val nodeId = intent.getLongExtra(NodeReminderScheduler.EXTRA_NODE_ID, -1L)
        val nodeTitle = intent.getStringExtra(NodeReminderScheduler.EXTRA_NODE_TITLE)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: context.getString(R.string.reminder_notification_default_title)
        val mapTitle = intent.getStringExtra(NodeReminderScheduler.EXTRA_MAP_TITLE)
            ?.trim()
            .orEmpty()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        NodeReminderScheduler.ensureNotificationChannel(context)

        val deepLinkUri = if (mapId > 0L && nodeId > 0L) {
            Uri.parse("mindflow://map/$mapId/node/$nodeId")
        } else if (mapId > 0L) {
            Uri.parse("mindflow://map/$mapId")
        } else {
            null
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = if (deepLinkUri != null) Intent.ACTION_VIEW else Intent.ACTION_MAIN
            data = deepLinkUri
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NodeReminderScheduler.requestCodeForNode(nodeId),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val bodyText = if (mapTitle.isNotEmpty()) {
            context.getString(R.string.reminder_notification_body_with_map, mapTitle)
        } else {
            context.getString(R.string.reminder_notification_body)
        }

        val notification = NotificationCompat.Builder(context, NodeReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(nodeTitle)
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(NodeReminderScheduler.requestCodeForNode(nodeId), notification)
        }
    }
}
