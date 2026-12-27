package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.MindFlowDatabase
import com.example.data.preferences.LocaleStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * MindFlow Home Screen AppWidget displaying up to 5 recent mind maps (tap to open directly)
 * and a "+" quick-capture button that launches straight into new map creation.
 * Supports automatic dark/light styling via values / values-night color resources.
 */
class MindFlowWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val localizedCtx = LocaleStorage.wrapContext(appContext)
                val db = MindFlowDatabase.getInstance(appContext)
                val recentMaps = db.mindMapDao().getAllMaps().take(MAX_MAPS)
                val nodeCounts = db.nodeDao().getAllNodes().groupingBy { it.mapId }.eachCount()

                appWidgetIds.forEach { widgetId ->
                    val views = buildRemoteViews(
                        context = appContext,
                        localizedCtx = localizedCtx,
                        recentMaps = recentMaps,
                        nodeCounts = nodeCounts,
                    )
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (_: Exception) {
                // Keep previous widget state intact if DB is momentarily busy
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildRemoteViews(
        context: Context,
        localizedCtx: Context,
        recentMaps: List<com.example.data.local.MindMapEntity>,
        nodeCounts: Map<Long, Int>,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_mindflow)
        views.setTextViewText(R.id.widget_subtitle_header, localizedCtx.getString(R.string.widget_recent_maps))
        views.setTextViewText(R.id.widget_empty_text, localizedCtx.getString(R.string.widget_empty_maps))

        // Header tap -> open MindFlow dashboard
        val homeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val homePendingIntent = PendingIntent.getActivity(
            context,
            REQ_HOME,
            homeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_logo, homePendingIntent)
        views.setOnClickPendingIntent(R.id.widget_app_title, homePendingIntent)
        views.setOnClickPendingIntent(R.id.widget_empty_text, homePendingIntent)

        // "+" Quick New Map button -> mindflow://new
        val newMapIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(MainActivity.URI_NEW_MAP)
            putExtra(MainActivity.EXTRA_QUICK_CREATE_MAP, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val newMapPendingIntent = PendingIntent.getActivity(
            context,
            REQ_NEW_MAP,
            newMapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_add_button, newMapPendingIntent)

        val rowIds = listOf(
            RowViews(R.id.widget_item_0, R.id.widget_item_0_title, R.id.widget_item_0_meta),
            RowViews(R.id.widget_item_1, R.id.widget_item_1_title, R.id.widget_item_1_meta),
            RowViews(R.id.widget_item_2, R.id.widget_item_2_title, R.id.widget_item_2_meta),
            RowViews(R.id.widget_item_3, R.id.widget_item_3_title, R.id.widget_item_3_meta),
            RowViews(R.id.widget_item_4, R.id.widget_item_4_title, R.id.widget_item_4_meta),
        )

        if (recentMaps.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty_text, View.VISIBLE)
            views.setViewVisibility(R.id.widget_list_container, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_empty_text, View.GONE)
            views.setViewVisibility(R.id.widget_list_container, View.VISIBLE)

            rowIds.forEachIndexed { idx, row ->
                val map = recentMaps.getOrNull(idx)
                if (map == null) {
                    views.setViewVisibility(row.containerId, View.GONE)
                } else {
                    views.setViewVisibility(row.containerId, View.VISIBLE)
                    val titlePrefix = if (map.isPinned) "★ " else ""
                    views.setTextViewText(row.titleId, "$titlePrefix${map.title}")

                    val count = nodeCounts[map.id] ?: 0
                    val relTime = DateUtils.getRelativeTimeSpanString(
                        map.updatedAt,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                        DateUtils.FORMAT_ABBREV_RELATIVE,
                    )
                    val meta = localizedCtx.getString(R.string.widget_map_meta, count, relTime)
                    views.setTextViewText(row.metaId, meta)

                    val openIntent = Intent(context, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        data = Uri.parse("mindflow://map/${map.id}")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    val openPendingIntent = PendingIntent.getActivity(
                        context,
                        REQ_MAP_BASE + idx,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(row.containerId, openPendingIntent)
                }
            }
        }

        return views
    }

    private data class RowViews(
        val containerId: Int,
        val titleId: Int,
        val metaId: Int,
    )

    companion object {
        private const val MAX_MAPS = 5
        private const val REQ_HOME = 7001
        private const val REQ_NEW_MAP = 7002
        private const val REQ_MAP_BASE = 7100

        /**
         * Requests an immediate refresh of all placed MindFlow home screen widgets.
         * Safe to call from any thread after map creation, rename, pin, import, or deletion.
         */
        fun requestRefresh(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val component = ComponentName(appContext, MindFlowWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val intent = Intent(appContext, MindFlowWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    appContext.sendBroadcast(intent)
                }
            }
        }
    }
}
