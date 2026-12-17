package com.gyan.r2store

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat

// Download progress on the system island / status bar.
//
// The download itself runs in the app process; this foreground service
// keeps the process alive while the user is in another app and posts an
// ongoing progress notification:
//   left  = R2 icon (small icon + app initial large icon)
//   right = percent (short critical text on Android 16 live updates)
//   tap / expand = app name, small icon, Pause/Resume and Cancel actions.
//
// Android 16 "promoted ongoing" (live update) APIs are called through
// reflection because this project compiles against SDK 34. On phones
// without live updates (including Vivo OriginOS builds that do not pick
// the notification up into Origin Island) the same notification still
// shows as a normal ongoing progress notification with Pause/Cancel.
object DownloadBridge {
 @Volatile var onPause: () -> Unit = {}
 @Volatile var onResume: () -> Unit = {}
 @Volatile var onCancel: () -> Unit = {}
 @Volatile var appId: String = ""
 @Volatile var appName: String = ""
 @Volatile var pct: Int = 0
 @Volatile var paused: Boolean = false
 @Volatile var active: Boolean = false

 fun start(ctx: Context, id: String, name: String) {
  appId = id; appName = name; pct = 0; paused = false; active = true
  val i = Intent(ctx, DownloadService::class.java)
   .setAction(DownloadService.ACTION_UPDATE)
  try { ContextCompat.startForegroundService(ctx, i) } catch (e: Exception) {}
 }

 fun update(ctx: Context, newPct: Int, newPaused: Boolean) {
  if (!active) return
  if (newPct == pct && newPaused == paused) return
  pct = newPct; paused = newPaused
  val i = Intent(ctx, DownloadService::class.java)
   .setAction(DownloadService.ACTION_UPDATE)
  try { ContextCompat.startForegroundService(ctx, i) } catch (e: Exception) {}
 }

 fun stop(ctx: Context) {
  active = false; pct = 0; paused = false
  try {
   ctx.startService(Intent(ctx, DownloadService::class.java)
    .setAction(DownloadService.ACTION_STOP))
  } catch (e: Exception) {}
 }
}

class DownloadService : Service() {
 companion object {
  const val ACTION_UPDATE = "com.gyan.r2store.DL_UPDATE"
  const val ACTION_PAUSE = "com.gyan.r2store.DL_PAUSE"
  const val ACTION_RESUME = "com.gyan.r2store.DL_RESUME"
  const val ACTION_CANCEL = "com.gyan.r2store.DL_CANCEL"
  const val ACTION_STOP = "com.gyan.r2store.DL_STOP"
  private const val NOTIF_ID = 4201
  private const val CHANNEL = "downloads_island"
 }

 override fun onBind(intent: Intent?): IBinder? = null

 override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
  when (intent?.action) {
   ACTION_PAUSE -> {
    DownloadBridge.paused = true
    try { DownloadBridge.onPause() } catch (e: Exception) {}
    show()
   }
   ACTION_RESUME -> {
    DownloadBridge.paused = false
    try { DownloadBridge.onResume() } catch (e: Exception) {}
    show()
   }
   ACTION_CANCEL -> {
    try { DownloadBridge.onCancel() } catch (e: Exception) {}
    // The download coroutine calls DownloadBridge.stop() when it unwinds;
    // hide immediately so Cancel feels instant.
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
   }
   ACTION_STOP -> {
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
   }
   else -> show()
  }
  return START_NOT_STICKY
 }

 private fun show() {
  if (!DownloadBridge.active) {
   stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return
  }
  val notif = build()
  try {
   if (Build.VERSION.SDK_INT >= 29)
    startForeground(NOTIF_ID, notif,
     ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
   else startForeground(NOTIF_ID, notif)
  } catch (e: Exception) {
   try { startForeground(NOTIF_ID, notif) } catch (e2: Exception) {}
  }
 }

 private fun actionIntent(action: String, code: Int): PendingIntent {
  val i = Intent(this, DownloadService::class.java).setAction(action)
  return PendingIntent.getService(this, code, i,
   PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 }

 private fun appIconBitmap(name: String): Bitmap {
  val size = 144
  val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bmp)
  val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  paint.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(),
   0xFF0E7C86.toInt(), 0xFF0A84FF.toInt(), Shader.TileMode.CLAMP)
  canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()),
   36f, 36f, paint)
  paint.shader = null
  paint.color = 0xFFFFFFFF.toInt()
  paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  paint.textSize = 64f
  paint.textAlign = Paint.Align.CENTER
  val initial = name.trim().firstOrNull()?.uppercase() ?: "R"
  val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
  canvas.drawText(initial, size / 2f, y, paint)
  return bmp
 }

 private fun build(): Notification {
  val nm = getSystemService(NotificationManager::class.java)
  if (nm.getNotificationChannel(CHANNEL) == null) {
   val ch = NotificationChannel(CHANNEL, "Downloads",
    NotificationManager.IMPORTANCE_LOW)
   ch.description = "Download progress with Pause and Cancel"
   ch.setShowBadge(false)
   ch.setSound(null, null)
   ch.enableVibration(false)
   ch.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
   nm.createNotificationChannel(ch)
  }
  val name = DownloadBridge.appName.ifBlank { "App" }
  val pct = DownloadBridge.pct.coerceIn(0, 100)
  val paused = DownloadBridge.paused
  val open = Intent(this, MainActivity::class.java)
   .putExtra("tab", 3)
   .putExtra("appId", DownloadBridge.appId)
   .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or
    Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val openPi = PendingIntent.getActivity(this, 4200, open,
   PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val b = Notification.Builder(this, CHANNEL)
   .setSmallIcon(R.drawable.ic_r2_download)
   .setLargeIcon(appIconBitmap(name))
   .setContentTitle(if (paused) "$name — paused" else "$name — $pct%")
   .setContentText(
    if (paused) "Download paused at $pct% — tap Resume to continue"
    else "Downloading $name • $pct%")
   .setSubText("R2 Store")
   .setProgress(100, pct, false)
   .setOngoing(true)
   .setOnlyAlertOnce(true)
   .setShowWhen(false)
   .setCategory(Notification.CATEGORY_PROGRESS)
   .setVisibility(Notification.VISIBILITY_PUBLIC)
   .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
   .setContentIntent(openPi)
  if (paused)
   b.addAction(Notification.Action.Builder(
    Icon.createWithResource(this, R.drawable.ic_r2_download),
    "Resume", actionIntent(ACTION_RESUME, 4202)).build())
  else
   b.addAction(Notification.Action.Builder(
    Icon.createWithResource(this, R.drawable.ic_r2_download),
    "Pause", actionIntent(ACTION_PAUSE, 4203)).build())
  b.addAction(Notification.Action.Builder(
   Icon.createWithResource(this, R.drawable.ic_r2_download),
   "Cancel", actionIntent(ACTION_CANCEL, 4204)).build())
  // Android 16 live update / promoted ongoing (Origin Island style):
  // percent on the right of the island chip, R2 icon on the left.
  // Reflection keeps this compiling on SDK 34; older phones ignore it.
  if (Build.VERSION.SDK_INT >= 36) {
   try {
    b.javaClass.getMethod("setShortCriticalText", String::class.java)
     .invoke(b, "$pct%")
   } catch (e: Exception) {}
   try {
    b.javaClass.getMethod("setRequestPromotedOngoing",
     java.lang.Boolean.TYPE).invoke(b, true)
   } catch (e: Exception) {}
   try {
    val styleCls = Class.forName("android.app.Notification\$ProgressStyle")
    val style = styleCls.getConstructor().newInstance()
    val segCls = Class.forName(
     "android.app.Notification\$ProgressStyle\$Segment")
    val seg = segCls.getConstructor(Integer.TYPE).newInstance(100)
    try {
     segCls.getMethod("setColor", Integer.TYPE)
      .invoke(seg, 0xFF30D158.toInt())
    } catch (e: Exception) {}
    styleCls.getMethod("setProgressSegments", List::class.java)
     .invoke(style, listOf(seg))
    styleCls.getMethod("setProgress", Integer.TYPE).invoke(style, pct)
    try {
     styleCls.getMethod("setProgressTrackerIcon", Icon::class.java)
      .invoke(style,
       Icon.createWithResource(this, R.drawable.ic_r2_download))
    } catch (e: Exception) {}
    b.javaClass.getMethod("setStyle", Notification.Style::class.java)
     .invoke(b, style)
   } catch (e: Exception) {}
  }
  return b.build()
 }
}
