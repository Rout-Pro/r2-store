package com.gyan.r2store

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

// Home-screen widget: shows how many updates are available and opens the
// Updates tab when tapped. The count is refreshed after each catalog check
// (in-app check and the 12-hour background check).
class UpdatesWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val count = context.getSharedPreferences("r2store", Context.MODE_PRIVATE)
            .getInt("widgetUpdatesCount", 0)
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context, count))
        }
    }
}

private fun buildViews(context: Context, count: Int): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_updates)
    views.setTextViewText(
        R.id.widget_count,
        if (count <= 0) "All apps up to date"
        else "$count update(s) available"
    )
    views.setTextViewText(
        R.id.widget_subtitle,
        if (count <= 0) "Tap to open Updates"
        else "Tap to review and update"
    )
    val intent = Intent(context, MainActivity::class.java)
        .putExtra("tab", 3)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pending = PendingIntent.getActivity(
        context, 11, intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.widget_root, pending)
    return views
}

fun updateStoreWidget(context: Context, count: Int) {
    try {
        context.getSharedPreferences("r2store", Context.MODE_PRIVATE)
            .edit().putInt("widgetUpdatesCount", count).apply()
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, UpdatesWidget::class.java)
        )
        for (id in ids) {
            manager.updateAppWidget(id, buildViews(context, count))
        }
    } catch (e: Exception) {
        // Widget refresh is best-effort; the in-app Updates tab is the source.
    }
}
