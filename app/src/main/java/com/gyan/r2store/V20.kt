package com.gyan.r2store

// R2 Store v2.0.0 additions. English UI only. Local/on-device unless the
// catalog says otherwise; no server data is invented.

import android.Manifest
import android.app.DatePickerDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

// ---- shared v2.0.0 state (theme + performance) ----
val themeModeState=mutableStateOf("Dark") // Dark / Light / System
val lightThemeState=mutableStateOf(false)
val perfModeState=mutableStateOf(false)
fun animationsOff():Boolean=batterySaverState.value||perfModeState.value

fun applyThemeMode(ctx:Context,mode:String){
 themeModeState.value=mode
 lightThemeState.value=when(mode){
  "Light"->true
  "System"->(ctx.resources.configuration.uiMode and
   android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=
   android.content.res.Configuration.UI_MODE_NIGHT_YES
  else->false}
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE).edit()
  .putString("themeMode",mode).apply()}

@Composable fun V20Card(icon:androidx.compose.ui.graphics.vector.ImageVector,title:String,
 content:@Composable ColumnScope.()->Unit){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(icon,title,tint=Accent,modifier=Modifier.size(20.dp))
   Text("  "+title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Spacer(Modifier.height(6.dp));content()}}

// ---- 10. Performance mode + 6. Dark/light theme ----
@Composable fun AppearanceCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 V20Card(Icons.Filled.DarkMode,"Appearance & performance"){
  Text("Theme",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
  Text("Dark keeps the black liquid-glass look. Light is a bright frosted "+
   "glass for daytime. System follows your phone setting. Saved on this phone.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=4.dp,bottom=8.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   listOf("Dark","Light","System").forEach{m->
    Chip(m,themeModeState.value==m){applyThemeMode(ctx,m)
     Toast.makeText(ctx,"Theme: "+m,Toast.LENGTH_SHORT).show()}}}
  Spacer(Modifier.height(14.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text("Performance mode",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
    Text(if(perfModeState.value)
      "ON: entry, press and shimmer animations are off and screens change "+
      "instantly, so the store opens and scrolls faster on slower phones."
     else "OFF: full liquid-glass animation. Turn on for faster opening "+
      "and scrolling on slower phones.",
     color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))}
   Switch(checked=perfModeState.value,onCheckedChange={on->
    perfModeState.value=on
    prefs.edit().putBoolean("perfMode",on).apply()},
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,
     checkedTrackColor=Green))}}}

// ---- 8. Developer announcement (catalog banner) ----
var announcementTitle=""; var announcementBody=""; var announcementAppId=""
@Composable fun AnnouncementBanner(apps:List<StoreApp>,onOpen:(StoreApp)->Unit){
 if(announcementTitle.isBlank()&&announcementBody.isBlank())return
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 val key=remember(announcementTitle,announcementBody){
  "announceDismissed_"+(announcementTitle+"|"+announcementBody).hashCode()}
 var dismissed by remember(key){mutableStateOf(prefs.getBoolean(key,false))}
 if(dismissed)return
 val target=apps.firstOrNull{it.id==announcementAppId}
 Column(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=6.dp)
  .clip(RoundedCornerShape(18.dp))
  .background(Brush.linearGradient(listOf(Accent.copy(alpha=0.16f),Card)))
  .border(1.dp,Line,RoundedCornerShape(18.dp))
  .padding(horizontal=14.dp,vertical=10.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Campaign,"Developer announcement",tint=Accent,
    modifier=Modifier.size(17.dp))
   Text("  From the developer",color=Accent,fontSize=12.sp,
    fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
   IconButton(onClick={dismissed=true
     prefs.edit().putBoolean(key,true).apply()},
    modifier=Modifier.size(32.dp)){
    Icon(Icons.Filled.Close,"Dismiss announcement",tint=Dim,
     modifier=Modifier.size(18.dp))}}
  if(announcementTitle.isNotBlank())
   Text(announcementTitle,color=Ink,fontWeight=FontWeight.Bold,fontSize=14.sp,
    maxLines=1,overflow=TextOverflow.Ellipsis,
    modifier=Modifier.padding(top=2.dp))
  if(announcementBody.isNotBlank())
   Text(announcementBody,color=Dim,fontSize=12.sp,maxLines=2,
    overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=3.dp))
  if(target!=null){Spacer(Modifier.height(6.dp))
   Button(onClick={onOpen(target)},modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(16.dp),
    contentPadding=PaddingValues(horizontal=14.dp,vertical=6.dp)){
    Text("Open "+target.name,fontWeight=FontWeight.SemiBold,fontSize=12.sp)}}}}

// ---- 1. App of the day (big daily pick, offset from Featured) ----
@Composable fun AppOfDaySection(apps:List<StoreApp>,installed:(StoreApp)->Int,
 downloads:Map<String,Dl>,onOpen:(StoreApp)->Unit,onAction:(StoreApp)->Unit,
 localCounts:Map<String,Int>){
 if(apps.isEmpty())return
 val day=Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
 // Offset by half the catalog so it differs from the Featured rotation.
 val pick=apps[(day-1+apps.size/2)%apps.size]
 Text("App of the day",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
  modifier=Modifier.padding(20.dp,16.dp,20.dp,2.dp))
 Text("One app in the spotlight each day. Tomorrow a different app is picked.",
  color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))
 Spacer(Modifier.height(6.dp))
 Column(Modifier.padding(horizontal=16.dp,vertical=6.dp).clip(RoundedCornerShape(22.dp))
  .background(Card)){
  Box(Modifier.fillMaxWidth()
   .background(Brush.linearGradient(listOf(Color(0xFF2A0000),Color.Black)))
   .pressScale().clickable{onOpen(pick)}
   .padding(horizontal=16.dp,vertical=12.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.clip(RoundedCornerShape(50))
     .background(R2Red.copy(alpha=0.22f))
     .padding(horizontal=10.dp,vertical=4.dp)){
     Text("APP OF THE DAY",color=Color.White,fontSize=10.sp,
      fontWeight=FontWeight.Bold,maxLines=1,softWrap=false)}
    Spacer(Modifier.weight(1f))
    Text(pick.versionName,color=Color(0xFFC9C9D1),fontSize=12.sp,
     maxLines=1,softWrap=false)}}
  Column(Modifier.padding(16.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    AppIcon(pick,52);Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Text(pick.name,color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold,
     maxLines=1,overflow=TextOverflow.Ellipsis)
      if(pick.devVerified){Spacer(Modifier.width(7.dp));VerifiedBadge(compact=true)}}
     Text(pick.sub,color=Dim,fontSize=13.sp)
     Text(ratingText(pick)+"  •  "+
      downloadsText(pick,localCounts[pick.id]?:0)+"  •  "+
      fmtSize(pick.sizeBytes),color=Dim,fontSize=12.sp,
      modifier=Modifier.padding(top=3.dp))}}
   Text(pick.about,color=Dim,fontSize=13.sp,maxLines=3,
    overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=10.dp))
   Spacer(Modifier.height(12.dp))
   Row{ActionButton(pick,installed(pick),downloads[pick.id]?:Dl.Idle){
     onAction(pick)}
    Spacer(Modifier.width(10.dp))
    OutlinedButton(onClick={onOpen(pick)},shape=RoundedCornerShape(16.dp),
     contentPadding=PaddingValues(horizontal=14.dp,vertical=6.dp)){
     Text("Details",color=Ink,fontSize=13.sp)}}}}}

// ---- 2. Download history search ----
@Composable fun HistorySearchCard(){
 val ctx=LocalContext.current
 var query by remember{mutableStateOf("")}
 var refresh by remember{mutableStateOf(0)}
 val entries=remember(refresh){HistoryLog.read(ctx)}
 val shown=if(query.isBlank())entries.take(10) else entries.filter{e->
  (e.event+" "+e.app+" "+e.from+" "+e.to).contains(query.trim(),true)}
 V20Card(Icons.Filled.ManageSearch,"Download history search"){
  Text("Search your download, update and install history on this phone "+
   "(latest 100 entries). Try an app name or \"Downloaded\".",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(10.dp))
  OutlinedTextField(value=query,onValueChange={query=it},singleLine=true,
   placeholder={Text("Search history",color=Dim)},
   leadingIcon={Icon(Icons.Filled.Search,"Search history",tint=Dim)},
   trailingIcon={if(query.isNotBlank())IconButton(onClick={query=""}){
    Icon(Icons.Filled.Close,"Clear",tint=Dim)}},
   modifier=Modifier.fillMaxWidth(),
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,
    unfocusedTextColor=Ink,focusedBorderColor=Accent,
    unfocusedBorderColor=Line))
  Spacer(Modifier.height(8.dp))
  if(entries.isEmpty())
   Text("No history yet. Downloads and updates will appear here.",
    color=Dim,fontSize=13.sp)
  else if(shown.isEmpty())
   Text("Nothing in your history matches \""+query.trim()+"\".",
    color=Dim,fontSize=13.sp)
  else{
   Text(shown.size.toString()+" result(s)"+
    if(query.isBlank()&&entries.size>10)" (showing latest 10 of "+
     entries.size+")" else "",
    color=Dim,fontSize=12.sp)
   shown.take(20).forEach{e->
    Column(Modifier.fillMaxWidth().padding(vertical=4.dp)
     .clip(RoundedCornerShape(16.dp)).background(Card2).padding(12.dp)){
     Row{Text(e.event+" — "+e.app,color=Ink,
       fontWeight=FontWeight.SemiBold,fontSize=13.sp,
       modifier=Modifier.weight(1f))
      Text(SimpleDateFormat("d MMM, h:mm a",Locale.ENGLISH)
       .format(Date(e.time)),color=Dim,fontSize=11.sp)}
     Text(e.from+"  →  "+e.to,color=Dim,fontSize=12.sp)}}}
  if(entries.isNotEmpty()){Spacer(Modifier.height(6.dp))
   OutlinedButton(onClick={HistoryLog.clear(ctx);refresh++
     Toast.makeText(ctx,"History cleared",Toast.LENGTH_SHORT).show()},
    shape=RoundedCornerShape(18.dp)){
    Text("Clear history",color=Color(0xFFFF453A),fontSize=13.sp)}}}}

// ---- 3+4+5. Languages, compatibility, update size (detail page) ----
fun androidName(api:Int):String=when(api){
 24->"Android 7.0";25->"Android 7.1";26->"Android 8.0";27->"Android 8.1"
 28->"Android 9";29->"Android 10";30->"Android 11";31->"Android 12"
 32->"Android 12L";33->"Android 13";34->"Android 14";35->"Android 15"
 36->"Android 16";else->"Android API "+api}
@Composable fun CompatibilityCard(a:StoreApp,installed:Int){
 val ctx=LocalContext.current
 val myApi=Build.VERSION.SDK_INT
 val myArchs=Build.SUPPORTED_ABIS?.toList()?:emptyList()
 val free=remember{freeSpaceBytes(ctx)}
 val need=a.sizeBytes+50_000_000L
 val apiOk=a.minSdk<=0||myApi>=a.minSdk
 val archOk=a.archs.isEmpty()||a.archs.any{it in myArchs}||
  a.archs.any{it.equals("universal",true)}
 val spaceOk=a.sizeBytes<=0||free>=need
 val allOk=apiOk&&archOk&&spaceOk
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(if(allOk)Icons.Filled.CheckCircle else Icons.Filled.Warning,
    "Compatibility",tint=if(allOk)Green else Color(0xFFFF9F0A),
    modifier=Modifier.size(20.dp))
   Text("  Compatibility with this phone",color=Ink,
    fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text(if(allOk)"This app should run on your phone."
   else "Check the lines below before installing.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(8.dp))
  CompatLine(apiOk,"Android version",
   "Needs "+(if(a.minSdk>0)androidName(a.minSdk)+" (API "+a.minSdk+") or newer"
    else "not listed in the catalog")+
   ". Your phone: "+androidName(myApi)+" (API "+myApi+").")
  CompatLine(archOk,"Processor (architecture)",
   "App build: "+(if(a.archs.isEmpty())"not listed in the catalog"
    else a.archs.joinToString(", "))+
   ". Your phone: "+myArchs.joinToString(", ")+".")
  CompatLine(spaceOk,"Storage space",
   "Download "+fmtSize(a.sizeBytes)+" plus about 50 MB working space. "+
   "Free on this phone: "+fmtSize(free)+".")
  if(installed in 0 until a.versionCode){
   Spacer(Modifier.height(8.dp))
   Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
    .background(Card2).padding(12.dp),
    verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Filled.Download,"Update size",tint=Accent,
     modifier=Modifier.size(20.dp))
    Text("  Update download size: "+fmtSize(a.sizeBytes)+" ("+
     a.sizeBytes+" bytes). Updates download the full APK; there is no "+
     "smaller delta update.",color=Ink,fontSize=13.sp)}}
  Spacer(Modifier.height(10.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Language,"Languages",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Languages",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=15.sp)}
  if(a.languages.isEmpty())
   Text("No language list is published in the catalog for this app yet.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  else{
   Spacer(Modifier.height(8.dp))
   LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(a.languages){lang->Text(lang,color=Ink,fontSize=13.sp,modifier=Modifier.clip(RoundedCornerShape(16.dp)).background(Card2).border(1.dp,LineStrong,RoundedCornerShape(16.dp)).padding(horizontal=12.dp,vertical=7.dp))}}
   Text("Developer-declared in the catalog. The store itself is English only.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}}}
@Composable fun CompatLine(ok:Boolean,label:String,value:String){
 Row(Modifier.padding(vertical=4.dp),verticalAlignment=Alignment.Top){
  Icon(if(ok)Icons.Filled.CheckCircle else Icons.Filled.Cancel,label,
   tint=if(ok)Green else Color(0xFFFF453A),modifier=Modifier.size(18.dp))
  Column(Modifier.padding(start=8.dp)){
   Text(label,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
   Text(value,color=Dim,fontSize=12.sp)}}}

// ---- 5. Total update size (Updates tab) ----
@Composable fun UpdateSizeCard(updates:List<StoreApp>){
 if(updates.isEmpty())return
 val total=updates.sumOf{it.sizeBytes}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(18.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Download,"Update size",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Total update download: "+fmtSize(total),color=Ink,
    fontWeight=FontWeight.SemiBold,fontSize=15.sp)}
  updates.forEach{a->
   Row(Modifier.fillMaxWidth().padding(top=6.dp)){
    Text(a.name+" "+a.versionName,color=Dim,fontSize=13.sp,
     modifier=Modifier.weight(1f))
    Text(fmtSize(a.sizeBytes),color=Ink,fontSize=13.sp,
     fontWeight=FontWeight.SemiBold)}}
  Text("Each update downloads the full APK. There is no smaller delta update.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}}

// ---- 7. Wishlist reminder date ----
data class WishReminder(val appId:String,val appName:String,val at:Long)
fun readWishReminders(ctx:Context):List<WishReminder>{
 val raw=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
  .getString("wishReminders","")?:""
 if(raw.isBlank())return emptyList()
 return try{val arr=JSONArray(raw);(0 until arr.length()).map{i->
  val o=arr.getJSONObject(i)
  WishReminder(o.optString("id"),o.optString("name"),o.optLong("at"))}}
 catch(e:Exception){emptyList()}}
fun writeWishReminders(ctx:Context,list:List<WishReminder>){
 val arr=JSONArray();list.forEach{r->arr.put(JSONObject()
  .put("id",r.appId).put("name",r.appName).put("at",r.at))}
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE).edit()
  .putString("wishReminders",arr.toString()).apply()}
class WishReminderWorker(ctx:Context,params:WorkerParameters):
 CoroutineWorker(ctx,params){
 override suspend fun doWork():Result{
  val appId=inputData.getString("appId")?:""
  val appName=inputData.getString("appName")?:"your wishlist app"
  val ctx=applicationContext
  val nm=ctx.getSystemService(NotificationManager::class.java)
  if(Build.VERSION.SDK_INT>=26)
   nm.createNotificationChannel(NotificationChannel("r2store-wishlist",
    "Wishlist reminders",NotificationManager.IMPORTANCE_DEFAULT))
  val intent=Intent(ctx,MainActivity::class.java).putExtra("appId",appId)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val pi=PendingIntent.getActivity(ctx,("wish"+appId).hashCode(),intent,
   PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val n=NotificationCompat.Builder(ctx,"r2store-wishlist")
   .setSmallIcon(android.R.drawable.stat_sys_download_done)
   .setContentTitle("Wishlist reminder: "+appName)
   .setContentText("You asked R2 Store to remind you about "+appName+
    ". Tap to open it in the store.")
   .setContentIntent(pi).setAutoCancel(true).build()
  if(notifPrefEnabled(ctx,"notifWishlist"))
   try{nm.notify(("wish"+appId).hashCode(),n)}catch(e:Exception){}
  writeWishReminders(ctx,readWishReminders(ctx).filter{it.appId!=appId})
  return Result.success()}}
fun scheduleWishReminder(ctx:Context,a:StoreApp,at:Long){
 val delay=(at-System.currentTimeMillis()).coerceAtLeast(60_000L)
 val req=OneTimeWorkRequestBuilder<WishReminderWorker>()
  .setInitialDelay(delay,TimeUnit.MILLISECONDS)
  .setInputData(workDataOf("appId" to a.id,"appName" to a.name)).build()
 WorkManager.getInstance(ctx).enqueueUniqueWork("wish-reminder-"+a.id,
  ExistingWorkPolicy.REPLACE,req)
 writeWishReminders(ctx,
  readWishReminders(ctx).filter{it.appId!=a.id}+WishReminder(a.id,a.name,at))}
@Composable fun WishlistReminderCard(apps:List<StoreApp>,wishlist:Set<String>){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 val reminders=remember(refresh){readWishReminders(ctx)}
 val wished=apps.filter{it.id in wishlist}
 var selectedId by remember{mutableStateOf("")}
 val selected=wished.firstOrNull{it.id==selectedId}?:wished.firstOrNull()
 val fmt=SimpleDateFormat("EEE d MMM, h:mm a",Locale.ENGLISH)
 fun setReminder(daysFromNow:Int){
  val a=selected?:return
  val cal=Calendar.getInstance().apply{
   add(Calendar.DAY_OF_YEAR,daysFromNow)
   set(Calendar.HOUR_OF_DAY,10);set(Calendar.MINUTE,0)
   set(Calendar.SECOND,0)}
  scheduleWishReminder(ctx,a,cal.timeInMillis);refresh++
  Toast.makeText(ctx,"Reminder set for "+a.name+" on "+
   fmt.format(Date(cal.timeInMillis)),Toast.LENGTH_LONG).show()}
 V20Card(Icons.Filled.NotificationsActive,"Wishlist reminder"){
  Text("Pick a wishlist app and a date. R2 Store will send a notification "+
   "that day at 10:00 AM; tapping it opens the app page. Android may "+
   "delay it a little to save battery.",
   color=Dim,fontSize=13.sp)
  if(wished.isEmpty()){
   Text("Your wishlist is empty. Tap the heart on an app first, then "+
    "come back here to set a reminder.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))}
  else{
   Spacer(Modifier.height(10.dp))
   LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(wished){a->Chip(a.name,selected?.id==a.id){selectedId=a.id}}}
   Spacer(Modifier.height(10.dp))
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    Chip("Tomorrow"){setReminder(1)}
    Chip("In 3 days"){setReminder(3)}
    Chip("In 1 week"){setReminder(7)}}
   Spacer(Modifier.height(8.dp))
   OutlinedButton(onClick={
     val a=selected?:return@OutlinedButton
     val now=Calendar.getInstance()
     DatePickerDialog(ctx,{_,y,m,d->
       val cal=Calendar.getInstance().apply{set(y,m,d,10,0,0)
        set(Calendar.MILLISECOND,0)}
       if(cal.timeInMillis<=System.currentTimeMillis())
        Toast.makeText(ctx,"Pick a future date",Toast.LENGTH_SHORT).show()
       else{scheduleWishReminder(ctx,a,cal.timeInMillis);refresh++
        Toast.makeText(ctx,"Reminder set for "+a.name+" on "+
         fmt.format(Date(cal.timeInMillis)),Toast.LENGTH_LONG).show()}},
      now.get(Calendar.YEAR),now.get(Calendar.MONTH),
      now.get(Calendar.DAY_OF_MONTH)).show()},
    shape=RoundedCornerShape(18.dp)){
    Icon(Icons.Filled.CalendarMonth,"Pick a date",tint=Ink,
     modifier=Modifier.size(18.dp))
    Text("  Pick a date",color=Ink)}}
  if(reminders.isNotEmpty()){
   Spacer(Modifier.height(10.dp))
   Text("Scheduled reminders",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=14.sp)
   reminders.sortedBy{it.at}.forEach{r->
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),
     verticalAlignment=Alignment.CenterVertically){
     Column(Modifier.weight(1f)){
      Text(r.appName,color=Ink,fontSize=13.sp,
       fontWeight=FontWeight.SemiBold)
      Text(fmt.format(Date(r.at)),color=Dim,fontSize=12.sp)}
     TextButton(onClick={
       WorkManager.getInstance(ctx).cancelUniqueWork("wish-reminder-"+r.appId)
       writeWishReminders(ctx,readWishReminders(ctx)
        .filter{it.appId!=r.appId});refresh++
       Toast.makeText(ctx,"Reminder cancelled",Toast.LENGTH_SHORT).show()}){
      Text("Cancel",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}}

// ---- 9. QR scan with camera (ZXing decode, Camera2 preview) ----
fun parseScannedAppId(text:String,apps:List<StoreApp>):StoreApp?{
 val t=text.trim()
 Regex("#app=([A-Za-z0-9_-]+)").find(t)?.groupValues?.get(1)?.let{id->
  apps.firstOrNull{it.id.equals(id,true)}?.let{return it}}
 apps.firstOrNull{it.id.equals(t,true)||it.name.equals(t,true)}?.let{return it}
 return apps.firstOrNull{t.contains("#app="+it.id,true)}}
@Composable fun QrScanCard(apps:List<StoreApp>,onOpen:(StoreApp)->Unit){
 var showScanner by remember{mutableStateOf(false)}
 var lastResult by remember{mutableStateOf("")}
 val ctx=LocalContext.current
 V20Card(Icons.Filled.QrCodeScanner,"Scan QR code"){
  Text("Point the camera at an R2 Store QR code (from Share or Gift) and "+
   "the app page opens here. Scanning happens on this phone; the camera "+
   "is used only while the scanner is open.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(10.dp))
  Button(onClick={showScanner=true},modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
   shape=RoundedCornerShape(18.dp)){
   Icon(Icons.Filled.QrCodeScanner,"Scan QR code",modifier=Modifier.size(18.dp))
   Text("  Scan QR code",fontWeight=FontWeight.SemiBold)}}
 if(showScanner)QrScannerDialog(
  onClose={showScanner=false},
  onResult={text->
   showScanner=false;lastResult=text
   val app=parseScannedAppId(text,apps)
   if(app!=null){Toast.makeText(ctx,"Opening "+app.name,
     Toast.LENGTH_SHORT).show();onOpen(app)}
   else Toast.makeText(ctx,
    if(text.contains("r2-store",true)||text.contains("R2Store",true))
     "That is the R2 Store link itself — you are already in R2 Store."
    else "QR code read, but it is not an R2 Store app code: "+
     text.take(80),Toast.LENGTH_LONG).show()})}
@Composable fun QrScannerDialog(onClose:()->Unit,onResult:(String)->Unit){
 val ctx=LocalContext.current
 var hasPermission by remember{mutableStateOf(
  ContextCompat.checkSelfPermission(ctx,Manifest.permission.CAMERA)==
   PackageManager.PERMISSION_GRANTED)}
 var denied by remember{mutableStateOf(false)}
 val launcher=rememberLauncherForActivityResult(
  ActivityResultContracts.RequestPermission()){granted->
  hasPermission=granted;denied=!granted}
 LaunchedEffect(Unit){if(!hasPermission)launcher.launch(Manifest.permission.CAMERA)}
 Dialog(onDismissRequest=onClose,
  properties=DialogProperties(usePlatformDefaultWidth=false)){
  Box(Modifier.fillMaxSize().background(Color.Black)){
   if(hasPermission)QrCameraPreview(onResult)
   else Column(Modifier.align(Alignment.Center).padding(28.dp),
    horizontalAlignment=Alignment.CenterHorizontally){
    Icon(Icons.Filled.PhotoCamera,"Camera permission",tint=Color.White,
     modifier=Modifier.size(44.dp))
    Text(if(denied)
      "Camera permission was denied, so QR scanning cannot start. "+
      "Allow camera access for R2 Store in Android Settings, then try again."
     else "Waiting for camera permission…",
     color=Color.White,fontSize=14.sp,modifier=Modifier.padding(top=12.dp))
    if(denied){Spacer(Modifier.height(14.dp))
     Button(onClick={launcher.launch(Manifest.permission.CAMERA)},
      colors=ButtonDefaults.buttonColors(containerColor=Accent,
       contentColor=Color.Black),shape=RoundedCornerShape(18.dp)){
      Text("Allow camera",fontWeight=FontWeight.SemiBold)}}}
   Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()
    .padding(horizontal=16.dp,vertical=14.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Glass)
      .border(1.dp,Line,RoundedCornerShape(14.dp))
      .padding(horizontal=12.dp,vertical=6.dp)){
      Text("Scan an R2 Store QR code",color=Ink,fontSize=13.sp,
       fontWeight=FontWeight.SemiBold)}
     Spacer(Modifier.weight(1f))
     IconButton(onClick=onClose,modifier=Modifier.clip(CircleShape)
      .background(Glass).border(1.dp,Line,CircleShape)){
      Icon(Icons.Filled.Close,"Close scanner",tint=Ink)}}}
   // viewfinder frame
   Box(Modifier.align(Alignment.Center).size(250.dp)
    .border(2.dp,Accent,RoundedCornerShape(24.dp)))
   Text("Keep the QR code inside the frame",
    color=Color.White,fontSize=13.sp,
    modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=44.dp))}}}
@Composable fun QrCameraPreview(onResult:(String)->Unit){
 val ctx=LocalContext.current
 val resultRef=remember{mutableStateOf(onResult)}
 resultRef.value=onResult
 AndroidView(factory={context->
  val texture=TextureView(context)
  val thread=HandlerThread("r2store-qr").apply{start()}
  val handler=Handler(thread.looper)
  var camera:CameraDevice?=null
  var session:CameraCaptureSession?=null
  var reader:ImageReader?=null
  var done=false
  fun closeAll(){
   try{session?.close()}catch(e:Exception){}
   try{camera?.close()}catch(e:Exception){}
   try{reader?.close()}catch(e:Exception){}
   thread.quitSafely()}
  texture.addOnAttachStateChangeListener(
   object:android.view.View.OnAttachStateChangeListener{
    override fun onViewAttachedToWindow(v:android.view.View){}
    override fun onViewDetachedFromWindow(v:android.view.View){closeAll()}})
  texture.surfaceTextureListener=object:TextureView.SurfaceTextureListener{
   override fun onSurfaceTextureAvailable(st:android.graphics.SurfaceTexture,
    w:Int,h:Int){
    try{
     val manager=context.getSystemService(CameraManager::class.java)
     val camId=manager.cameraIdList.firstOrNull{id->
      manager.getCameraCharacteristics(id)
       .get(CameraCharacteristics.LENS_FACING)==
       CameraCharacteristics.LENS_FACING_BACK}
      ?:manager.cameraIdList.firstOrNull()?:return
     st.setDefaultBufferSize(1280,720)
     val previewSurface=Surface(st)
     val imageReader=ImageReader.newInstance(1280,720,
      ImageFormat.YUV_420_888,2)
     reader=imageReader
     var lastDecode=0L
     imageReader.setOnImageAvailableListener({r->
      val image=r.acquireLatestImage()?:return@setOnImageAvailableListener
      try{
       val now=System.currentTimeMillis()
       if(done||now-lastDecode<280)return@setOnImageAvailableListener
       lastDecode=now
       val plane=image.planes[0]
       val buffer=plane.buffer
       val rowStride=plane.rowStride
       val iw=image.width;val ih=image.height
       val data=ByteArray(rowStride*ih)
       buffer.get(data,0,minOf(data.size,buffer.remaining()))
       val source=PlanarYUVLuminanceSource(data,rowStride,ih,0,0,iw,ih,false)
       val bitmap=BinaryBitmap(HybridBinarizer(source))
       val text=try{MultiFormatReader().decode(bitmap).text}
        catch(e:Exception){null}
       if(!text.isNullOrBlank()&&!done){done=true
        texture.post{resultRef.value(text)}}}
      catch(e:Exception){}
      finally{image.close()}},handler)
     if(ContextCompat.checkSelfPermission(context,
        Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return
     manager.openCamera(camId,object:CameraDevice.StateCallback(){
      override fun onOpened(device:CameraDevice){
       camera=device
       try{
        device.createCaptureSession(
         listOf(previewSurface,imageReader.surface),
         object:CameraCaptureSession.StateCallback(){
          override fun onConfigured(s:CameraCaptureSession){
           session=s
           try{
            val req=device.createCaptureRequest(
             CameraDevice.TEMPLATE_PREVIEW).apply{
             addTarget(previewSurface);addTarget(imageReader.surface)
             set(CaptureRequest.CONTROL_AF_MODE,
              CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)}
            s.setRepeatingRequest(req.build(),null,handler)
           }catch(e:Exception){}}
          override fun onConfigureFailed(s:CameraCaptureSession){}},
         handler)
       }catch(e:Exception){}}
      override fun onDisconnected(device:CameraDevice){device.close()}
      override fun onError(device:CameraDevice,error:Int){device.close()}},
      handler)
    }catch(e:Exception){}}
   override fun onSurfaceTextureSizeChanged(
    st:android.graphics.SurfaceTexture,w:Int,h:Int){}
   override fun onSurfaceTextureDestroyed(
    st:android.graphics.SurfaceTexture):Boolean{closeAll();return true}
   override fun onSurfaceTextureUpdated(st:android.graphics.SurfaceTexture){}}
  texture},modifier=Modifier.fillMaxSize())}
