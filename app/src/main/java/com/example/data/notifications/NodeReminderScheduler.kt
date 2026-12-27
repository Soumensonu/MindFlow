package com.example.data.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import java.text.DateFormat
import java.util.Date

/**
 * Reliable, Play-Policy-compliant local reminder scheduler using AlarmManager.
 * Uses setExactAndAllowWhileIdle only when already permitted on API 31+; otherwise
 * falls back cleanly to setAndAllowWhileIdle without declaring restricted exact-alarm permissions.
 */
object NodeReminderScheduler {

    const val CHANNEL_ID = "mindflow_node_reminders"
    const val EXTRA_MAP_ID = "extra_map_id"
    const val EXTRA_NODE_ID = "extra_node_id"
    const val EXTRA_NODE_TITLE = "extra_node_title"
    const val EXTRA_MAP_TITLE = "extra_map_title"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun scheduleReminder(
        context: Context,
        mapId: Long,
        nodeId: Long,
        nodeTitle: String,
        mapTitle: String,
        triggerAtMs: Long,
    ): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        ensureNotificationChannel(context)
        val pendingIntent = buildPendingIntent(
            context = context,
            mapId = mapId,
            nodeId = nodeId,
            nodeTitle = nodeTitle,
            mapTitle = mapTitle,
        )
        return try {
            val safeTrigger = triggerAtMs.coerceAtLeast(System.currentTimeMillis() + 5_000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        safeTrigger,
                        pendingIntent,
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        safeTrigger,
                        pendingIntent,
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    safeTrigger,
                    pendingIntent,
                )
            }
            true
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs.coerceAtLeast(System.currentTimeMillis() + 5_000L),
                    pendingIntent,
                )
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun cancelReminder(context: Context, nodeId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, NodeReminderReceiver::class.java)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val existing = PendingIntent.getBroadcast(context, requestCodeForNode(nodeId), intent, flags)
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    fun requestCodeForNode(nodeId: Long): Int {
        return ((nodeId xor (nodeId ushr 32)).toInt() * 31 + 17) and 0x7FFFFFFF
    }

    private fun buildPendingIntent(
        context: Context,
        mapId: Long,
        nodeId: Long,
        nodeTitle: String,
        mapTitle: String,
    ): PendingIntent {
        val intent = Intent(context, NodeReminderReceiver::class.java).apply {
            putExtra(EXTRA_MAP_ID, mapId)
            putExtra(EXTRA_NODE_ID, nodeId)
            putExtra(EXTRA_NODE_TITLE, nodeTitle)
            putExtra(EXTRA_MAP_TITLE, mapTitle)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCodeForNode(nodeId), intent, flags)
    }

    fun formatReminderDateTime(triggerAtMs: Long): String {
        val formatter = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        return formatter.format(Date(triggerAtMs))
    }
}
