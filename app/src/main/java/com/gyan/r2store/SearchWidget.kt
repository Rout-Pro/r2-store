package com.gyan.r2store

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

// Home-screen search widget (v2.2.0): one tap opens R2 Store search.
class SearchWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildSearchViews(context))
        }
    }
}

private fun buildSearchViews(context: Context): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_search)
    val intent = Intent(context, MainActivity::class.java)
        .putExtra("tab", 1)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pending = PendingIntent.getActivity(
        context, 14, intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.widget_search_root, pending)
    return views
}
