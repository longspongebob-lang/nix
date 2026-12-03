package com.anilili.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.anilili.AnililiLinkActivity
import com.anilili.MainActivity
import com.anilili.R
import com.anilili.data.AppGraph
import com.anilili.data.model.AiringSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Home-screen widget showing up to 4 anime episodes airing today.
 */
class AiringTodayWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                AppGraph.init(context.applicationContext)
                val today = LocalDate.now(ZoneId.systemDefault())
                val items = runCatching { AppGraph.repository.schedule(today) }
                    .getOrDefault(emptyList())
                    .filter { it.media != null }
                    .take(4)
                for (appWidgetId in appWidgetIds) {
                    appWidgetManager.updateAppWidget(appWidgetId, buildViews(context, items))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, AiringTodayWidgetProvider::class.java),
            )
            onUpdate(context, manager, ids)
        }
    }

    private fun buildViews(
        context: Context,
        items: List<AiringSchedule>,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_airing_today)

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_airing_header, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_airing_empty, openAppIntent)

        val refreshIntent = PendingIntent.getBroadcast(
            context,
            2,
            Intent(context, AiringTodayWidgetProvider::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_airing_refresh, refreshIntent)

        val rowIds = listOf(
            Triple(R.id.airing_row_1, R.id.airing_row_1_title, R.id.airing_row_1_sub),
            Triple(R.id.airing_row_2, R.id.airing_row_2_title, R.id.airing_row_2_sub),
            Triple(R.id.airing_row_3, R.id.airing_row_3_title, R.id.airing_row_3_sub),
            Triple(R.id.airing_row_4, R.id.airing_row_4_title, R.id.airing_row_4_sub),
        )

        if (items.isEmpty()) {
            views.setViewVisibility(R.id.widget_airing_empty, View.VISIBLE)
            views.setTextViewText(R.id.widget_airing_empty, "No airing schedule available. Tap ↻ to retry.")
            rowIds.forEach { (rowId, _, _) -> views.setViewVisibility(rowId, View.GONE) }
            return views
        }

        val timeFmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
        views.setViewVisibility(R.id.widget_airing_empty, View.GONE)
        rowIds.forEachIndexed { index, (rowId, titleId, subId) ->
            val item = items.getOrNull(index)
            val media = item?.media
            if (item == null || media == null) {
                views.setViewVisibility(rowId, View.GONE)
            } else {
                views.setViewVisibility(rowId, View.VISIBLE)
                views.setTextViewText(titleId, media.title.preferred)
                val timeLabel = timeFmt.format(Instant.ofEpochSecond(item.airingAt))
                views.setTextViewText(subId, "Ep ${item.episode} · $timeLabel")

                val animeUri = Uri.parse("nix://anime/${media.id}")
                val openDetailIntent = PendingIntent.getActivity(
                    context,
                    200 + index,
                    Intent(Intent.ACTION_VIEW, animeUri, context, AnililiLinkActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(rowId, openDetailIntent)
            }
        }
        return views
    }

    companion object {
        const val ACTION_REFRESH = "com.nix.app.widget.AIRING_TODAY_REFRESH"
    }
}
