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
import com.anilili.data.library.LibraryStore
import kotlin.math.roundToInt

/**
 * Home-screen widget showing the 3 most recent "Continue Watching" entries in Nix.
 */
class ContinueWatchingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        LibraryStore.init(context.applicationContext)
        val entries = LibraryStore.history.value.take(3)
        for (appWidgetId in appWidgetIds) {
            val views = buildViews(context, entries)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, ContinueWatchingWidgetProvider::class.java),
            )
            onUpdate(context, manager, ids)
        }
    }

    private fun buildViews(
        context: Context,
        entries: List<com.anilili.data.library.HistoryEntry>,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_continue_watching)

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_header, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_empty, openAppIntent)

        val refreshIntent = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, ContinueWatchingWidgetProvider::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent)

        val rowIds = listOf(
            Triple(R.id.row_1, R.id.row_1_title, R.id.row_1_sub),
            Triple(R.id.row_2, R.id.row_2_title, R.id.row_2_sub),
            Triple(R.id.row_3, R.id.row_3_title, R.id.row_3_sub),
        )

        if (entries.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            rowIds.forEach { (rowId, _, _) -> views.setViewVisibility(rowId, View.GONE) }
            return views
        }

        views.setViewVisibility(R.id.widget_empty, View.GONE)
        rowIds.forEachIndexed { index, (rowId, titleId, subId) ->
            val entry = entries.getOrNull(index)
            if (entry == null) {
                views.setViewVisibility(rowId, View.GONE)
            } else {
                views.setViewVisibility(rowId, View.VISIBLE)
                views.setTextViewText(titleId, entry.title)
                val pct = (entry.progressFraction * 100f).roundToInt()
                val sub = if (pct > 0) {
                    "Ep ${entry.episodeLabel} · $pct% watched"
                } else {
                    "Ep ${entry.episodeLabel} · Tap to resume"
                }
                views.setTextViewText(subId, sub)

                val watchUri = Uri.parse("nix://watch/${entry.anilistId}/${entry.episodeLabel}")
                val resumeIntent = PendingIntent.getActivity(
                    context,
                    100 + index,
                    Intent(Intent.ACTION_VIEW, watchUri, context, AnililiLinkActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(rowId, resumeIntent)
            }
        }
        return views
    }

    companion object {
        const val ACTION_REFRESH = "com.nix.app.widget.CONTINUE_WATCHING_REFRESH"
    }
}
