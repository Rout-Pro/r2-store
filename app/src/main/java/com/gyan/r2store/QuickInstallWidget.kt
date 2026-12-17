package com.gyan.r2store

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

// Quick install home-screen widget (v1.8.0): shows the next app to install
// or update and opens that app's install page in R2 Store when tapped.
// Android always asks the user to confirm an install, so this widget never
// installs anything by itself; the label on the widget says so.
class QuickInstallWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildQuickViews(context))
        }
    }
}

private fun buildQuickViews(context: Context): RemoteViews {
    val prefs = context.getSharedPreferences("r2store", Context.MODE_PRIVATE)
    val appId = prefs.getString("widgetQuickAppId", "") ?: ""
    val appName = prefs.getString("widgetQuickAppName", "") ?: ""
    val status = prefs.getString("widgetQuickStatus", "") ?: ""
    val views = RemoteViews(context.packageName, R.layout.widget_quick)
    views.setTextViewText(
        R.id.widget_quick_name,
        if (appName.isBlank()) "Open R2 Store" else appName
    )
    views.setTextViewText(
        R.id.widget_quick_status,
        if (status.isBlank()) "Tap to browse free apps by Gyan" else status
    )
    val intent = Intent(context, MainActivity::class.java)
        .putExtra("appId", appId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pending = PendingIntent.getActivity(
        context, 12, intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.widget_quick_root, pending)
    return views
}

fun updateQuickWidget(context: Context, appId: String, appName: String, status: String) {
    try {
        context.getSharedPreferences("r2store", Context.MODE_PRIVATE).edit()
            .putString("widgetQuickAppId", appId)
            .putString("widgetQuickAppName", appName)
            .putString("widgetQuickStatus", status)
            .apply()
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, QuickInstallWidget::class.java)
        )
        for (id in ids) {
            manager.updateAppWidget(id, buildQuickViews(context))
        }
    } catch (e: Exception) {
        // Widget refresh is best-effort; the in-app pages are the source.
    }
}
