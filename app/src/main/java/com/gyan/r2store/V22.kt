package com.gyan.r2store

// R2 Store v2.2.0 additions. English UI only. Estimates are labelled as
// estimates; nothing here invents server data.

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---- shared v2.2.0 state ----
val catalogFetchedAtState=mutableStateOf(0L)
val catalogSourceState=mutableStateOf("Bundled catalog")
var catalogSupportUrl="https://github.com/Rout-Pro/r2-store/issues"

fun fmtDateTime(t:Long):String=if(t<=0)"Unknown"
 else SimpleDateFormat("d MMM yyyy, h:mm a",Locale.ENGLISH).format(Date(t))

fun catalogAgeText(t:Long):String{
 if(t<=0)return "date unknown"
 val mins=((System.currentTimeMillis()-t)/60000).coerceAtLeast(0)
 return when{mins<2->"just now";mins<60->"$mins minute(s) ago"
  mins<1440->"${mins/60} hour(s) ago";else->"${mins/1440} day(s) ago"}}

// ---- 5. Offline catalog date ----
@Composable fun CatalogDateCard(){
 val fetched=catalogFetchedAtState.value
 V20Card(Icons.Filled.CloudDownload,"Catalog date"){
  Text("Catalog in use: "+catalogSourceState.value+".",color=Ink,fontSize=13.sp)
  Text("Last downloaded from GitHub: "+fmtDateTime(fetched)+
   " ("+catalogAgeText(fetched)+").",color=Dim,fontSize=13.sp,
   modifier=Modifier.padding(top=4.dp))
  Text("When you are offline, R2 Store shows this saved catalog and its "+
   "saved images. Downloads still need internet. If this date is old, "+
   "connect to the internet and tap Check for updates.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=6.dp))}}

// ---- 1. Update calendar (expected, estimated from release history) ----
fun parseHistDate(s:String):Long?{
 for(fmt in listOf("yyyy-MM-dd","d MMM yyyy","MMM d, yyyy")){
  try{return SimpleDateFormat(fmt,Locale.ENGLISH).parse(s.trim())?.time}
  catch(e:Exception){}}
 return null}

data class ExpectedUpdate(val app:StoreApp,val lastDate:Long,
 val cadenceDays:Long,val expectedDate:Long)

fun expectedUpdate(a:StoreApp):ExpectedUpdate?{
 val dates=a.history.mapNotNull{parseHistDate(it.date)}.sorted()
 if(dates.size<2)return null
 val gaps=dates.zipWithNext{b,c->(c-b)/86400000L}.filter{it>=0}
 if(gaps.isEmpty())return null
 // Same-day release bursts would predict tomorrow, which is not honest.
 // Use the average gap with a one-week floor, labelled as an estimate.
 val cadence=maxOf(7L,gaps.average().toLong())
 val last=dates.last()
 return ExpectedUpdate(a,last,cadence,last+cadence*86400000L)}

@Composable fun UpdateCalendarCard(apps:List<StoreApp>,onOpen:(StoreApp)->Unit){
 val fmt=SimpleDateFormat("d MMM yyyy",Locale.ENGLISH)
 val rows=apps.mapNotNull{expectedUpdate(it)}.sortedBy{it.expectedDate}
 val noEstimate=apps.filter{expectedUpdate(it)==null}
 V20Card(Icons.Filled.CalendarMonth,"Update calendar (expected)"){
  Text("Rough estimate from each app's past release dates in the catalog. "+
   "This is not a promise: Gyan releases an update when it is ready, "+
   "which can be earlier or later than the date shown.",
   color=Dim,fontSize=12.sp)
  Spacer(Modifier.height(8.dp))
  if(rows.isEmpty())Text("Not enough release history yet to estimate.",
   color=Dim,fontSize=13.sp)
  rows.forEach{r->
   val past=r.expectedDate<System.currentTimeMillis()
   Row(Modifier.fillMaxWidth().padding(vertical=4.dp)
    .clip(RoundedCornerShape(16.dp)).background(Card2)
    .clickable{onOpen(r.app)}.padding(14.dp),
    verticalAlignment=Alignment.CenterVertically){
    AppIcon(r.app,40);Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)){
     Text(r.app.name+"  •  current "+r.app.versionName,color=Ink,
      fontWeight=FontWeight.SemiBold,fontSize=14.sp)
     Text("Last release "+fmt.format(Date(r.lastDate))+
      "  •  about every "+r.cadenceDays+" day(s)",color=Dim,fontSize=12.sp)
     Text(if(past)"Expected window has passed — an update could arrive any time."
      else "Next update expected around "+fmt.format(Date(r.expectedDate))+".",
      color=if(past)Color(0xFFFF9F0A) else Accent,fontSize=12.sp,
      fontWeight=FontWeight.SemiBold)}}}
  if(noEstimate.isNotEmpty())Text("No estimate yet (only one release so far): "+
   noEstimate.joinToString(", "){it.name}+".",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}}

// ---- 4. Launcher icon badge (where the launcher supports it) ----
// Android has no universal badge API: most launchers show the number from
// an active notification. So the badge is a quiet, ongoing notification
// carrying the update count; launchers that support badges show it on the
// R2 Store icon, others simply show the notification. Count 0 removes it.
fun updateLauncherBadge(ctx:Context,count:Int){
 try{
  val nm=ctx.getSystemService(NotificationManager::class.java)
  if(count<=0){nm.cancel(43);return}
  if(!ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
    .getBoolean("iconBadge",true)){nm.cancel(43);return}
  nm.createNotificationChannel(NotificationChannel("badge",
   "Update badge",NotificationManager.IMPORTANCE_LOW).apply{
   setShowBadge(true);description="Shows the update count on the R2 Store icon where the launcher supports badges."})
  val intent=Intent(ctx,MainActivity::class.java).putExtra("tab",3)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val pi=PendingIntent.getActivity(ctx,43,intent,
   PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  nm.notify(43,NotificationCompat.Builder(ctx,"badge")
   .setSmallIcon(android.R.drawable.stat_sys_download_done)
   .setContentTitle(count.toString()+" update(s) available in R2 Store")
   .setContentText("Tap to review and update")
   .setNumber(count).setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
   .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi).build())
 }catch(e:Exception){}}

@Composable fun IconBadgeCard(updates:Int){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var on by remember{mutableStateOf(prefs.getBoolean("iconBadge",true))}
 V20Card(Icons.Filled.Badge,"Icon badge for updates"){
  Text("Show the number of available updates on the R2 Store home-screen "+
   "icon, where your launcher supports icon badges. Android has no single "+
   "badge system, so R2 Store uses a quiet notification carrying the "+
   "count; some launchers show it as an icon badge, others only as a "+
   "notification. It needs notification permission and disappears when "+
   "everything is up to date.",color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(8.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Text(if(on)"Badge on" else "Badge off",color=Ink,fontSize=14.sp,
    modifier=Modifier.weight(1f))
   Switch(checked=on,onCheckedChange={v->on=v
    prefs.edit().putBoolean("iconBadge",v).apply()
    updateLauncherBadge(ctx,if(v)updates else 0)
    Toast.makeText(ctx,if(v)"Icon badge on" else "Icon badge off",
     Toast.LENGTH_SHORT).show()})}}}

// ---- 3. Search shortcut widget ----
@Composable fun SearchWidgetCard(){
 val ctx=LocalContext.current
 V20Card(Icons.Filled.Search,"Search widget & shortcut"){
  Text("A home-screen search widget that opens R2 Store search in one tap. "+
   "Long-pressing the R2 Store icon also has a Search shortcut.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(12.dp))
  Button(onClick={
   try{val mgr=AppWidgetManager.getInstance(ctx)
    if(mgr.isRequestPinAppWidgetSupported){
     val ok=mgr.requestPinAppWidget(
      ComponentName(ctx,SearchWidget::class.java),null,null)
     Toast.makeText(ctx,if(ok)"Confirm on your home screen to add the search widget"
      else "Your launcher did not accept the widget request. Long-press "+
       "the home screen, tap Widgets, then R2 Store Search.",
      Toast.LENGTH_LONG).show()}
    else Toast.makeText(ctx,"Long-press the home screen, tap Widgets, "+
     "then choose R2 Store Search.",Toast.LENGTH_LONG).show()
   }catch(e:Exception){
    Toast.makeText(ctx,"Long-press the home screen, tap Widgets, "+
     "then choose R2 Store Search.",Toast.LENGTH_LONG).show()}},
   modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
   shape=RoundedCornerShape(18.dp)){
   Text("Add search widget",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}

// ---- 6/7/8. Support link, Privacy policy, Terms ----
fun openSupport(ctx:Context,url:String){
 val target=url.ifBlank{catalogSupportUrl}
 if(!target.startsWith("https://")){
  Toast.makeText(ctx,"Support link blocked: only secure https links open.",
   Toast.LENGTH_LONG).show();return}
 try{ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(target))
  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
 catch(e:Exception){Toast.makeText(ctx,"No browser found to open the support link",
  Toast.LENGTH_LONG).show()}}

@Composable fun LegalDialog(title:String,body:String,onClose:()->Unit){
 Dialog(onDismissRequest=onClose){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
   .background(Card).border(1.dp,Line,RoundedCornerShape(26.dp))
   .verticalScroll(rememberScrollState()).padding(22.dp)){
   Text(title,color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold)
   Spacer(Modifier.height(8.dp));AnimatedDeveloperCredit()
   Text(body,color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=10.dp))
   Spacer(Modifier.height(16.dp))
   Button(onClick=onClose,modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Text("Close",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}}

val PRIVACY_POLICY_TEXT=
 "Developed by Gyan. R2 Store is Gyan's own app store. This policy explains, in plain English, "+
 "what the store itself does with data.\n\n"+
 "What stays on your phone\n"+
 "• Your profile name and avatar colour, wishlist, ratings, reviews, app "+
 "notes, feedback, app requests, search history, download history, PINs "+
 "(stored only as salted hashes) and settings are saved on this device.\n"+
 "• Ratings, reviews and download counts are on-device only unless you "+
 "set up your own Supabase backend in Profile and enter its project URL "+
 "and publishable anon key in the app. R2 Store never asks for a "+
 "service_role key, password or token.\n\n"+
 "What leaves your phone\n"+
 "• The app catalog and app images are downloaded from GitHub "+
 "(raw.githubusercontent.com / github.com). GitHub sees the usual network "+
 "request (such as your IP address) when those files are fetched.\n"+
 "• Apps you install are downloaded from each app's GitHub release link "+
 "shown in its safety check.\n"+
 "• If you tap Share, feedback share, or a support link, only what you "+
 "choose to send goes to the app or page you pick.\n\n"+
 "Permissions\n"+
 "• Internet: catalog, images and downloads. Notifications: update "+
 "alerts and the icon badge. Camera: only when you scan a QR code. "+
 "Install apps: Android asks you to allow R2 Store to install apps, and "+
 "you confirm every install yourself.\n\n"+
 "No ads, no tracking SDKs, and no sale of data. Each app in the catalog "+
 "also has its own Data safety section on its page, declared by the "+
 "developer and not independently audited.\n\n"+
 "Deleting data: clear the cache in Profile, reset settings, or uninstall "+
 "R2 Store to remove its on-device data."

val TERMS_TEXT=
 "By using R2 Store you agree to these simple terms.\n\n"+
 "1. R2 Store offers apps made by Gyan for direct download. The apps are "+
 "free unless an app page clearly says otherwise.\n\n"+
 "2. Every install is confirmed by you. Before installing, R2 Store shows "+
 "a safety check (file size, SHA-256, signature and permissions) so you "+
 "can cancel if anything looks wrong. Android may warn about installing "+
 "from outside Google Play; that choice is yours.\n\n"+
 "3. Apps are provided as-is, without warranty. Features marked NOT "+
 "CONFIGURED need your own account or key (for example a reviews backend) "+
 "and do not work until you set them up.\n\n"+
 "4. Do not use R2 Store or its apps to break the law, harm other people, "+
 "or access accounts, devices or data that are not yours.\n\n"+
 "5. Update dates in the Update calendar are estimates from past release "+
 "history, not promises.\n\n"+
 "6. The catalog, prices (free), screenshots and descriptions can change "+
 "when Gyan publishes an update. The version and size shown before "+
 "download are the ones checked in the safety check.\n\n"+
 "7. Support is provided through the support link in the app on a "+
 "best-effort basis."

@Composable fun SupportLegalCard(){
 val ctx=LocalContext.current
 var show by remember{mutableStateOf("")}
 V20Card(Icons.Filled.SupportAgent,"Support, privacy & terms"){
  Text("Get help, or read how R2 Store handles data and the terms of use. "+
   "Support opens the R2 Store GitHub issues page in your browser; "+
   "nothing is sent unless you write and submit it there.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
   Button(onClick={openSupport(ctx,"")},modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Text("Support link",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   OutlinedButton(onClick={show="privacy"},shape=RoundedCornerShape(18.dp)){
    Text("Privacy policy",color=Ink,fontSize=13.sp)}}
  Spacer(Modifier.height(10.dp))
  OutlinedButton(onClick={show="terms"},shape=RoundedCornerShape(18.dp)){
   Text("Terms of use",color=Ink,fontSize=13.sp)}}
 if(show=="privacy")LegalDialog("Privacy policy",PRIVACY_POLICY_TEXT){show=""}
 if(show=="terms")LegalDialog("Terms of use",TERMS_TEXT){show=""}}

// ---- 9. Uninstall shortcut (detail page) ----
@Composable fun UninstallSupportRow(a:StoreApp,installed:Int){
 val ctx=LocalContext.current
 Spacer(Modifier.height(10.dp))
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
  OutlinedButton(onClick={openSupport(ctx,a.supportUrl)},
   shape=RoundedCornerShape(20.dp)){
   Icon(Icons.Filled.SupportAgent,"Support",tint=Ink,
    modifier=Modifier.size(18.dp))
   Text("  Support",color=Ink)}
  if(installed>=0)OutlinedButton(onClick={
    try{ctx.startActivity(Intent(Intent.ACTION_DELETE,
      Uri.parse("package:"+a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
    catch(e:Exception){Toast.makeText(ctx,
      "Android could not open the uninstall screen for "+a.name,
      Toast.LENGTH_LONG).show()}},
   shape=RoundedCornerShape(20.dp)){
   Icon(Icons.Filled.Delete,"Uninstall",tint=Color(0xFFFF453A),
    modifier=Modifier.size(18.dp))
   Text("  Uninstall",color=Color(0xFFFF453A))}}
 if(installed>=0)Text("Uninstall opens Android's own uninstall screen for "+
  a.name+". Android asks you to confirm; R2 Store cannot uninstall an app "+
  "by itself.",color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}

// ---- 10. Clear cache ----
fun dirSize(f:File):Long=try{
 if(!f.exists())0L else if(f.isFile)f.length()
 else f.walkTopDown().filter{it.isFile}.sumOf{it.length()}}catch(e:Exception){0L}

@Composable fun ClearCacheCard(){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 val imgDir=File(ctx.filesDir,"imgs")
 val imgSize=remember(refresh){dirSize(imgDir)}
 val cacheSize=remember(refresh){dirSize(ctx.cacheDir)}
 val catalogFile=File(ctx.filesDir,"catalog_cache.json")
 val catalogSize=remember(refresh){dirSize(catalogFile)}
 V20Card(Icons.Filled.CleaningServices,"Clear cache"){
  Text("Saved app images: "+fmtSize(imgSize)+
   "  •  Temporary cache: "+fmtSize(cacheSize)+
   "  •  Saved catalog: "+fmtSize(catalogSize)+".",
   color=Dim,fontSize=13.sp)
  Text("Clearing cache does not uninstall apps and does not delete your "+
   "wishlist, ratings, notes or downloaded APK files (those are in "+
   "Storage cleaner). Images and the catalog download again when you are "+
   "online.",color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
   OutlinedButton(onClick={
     val freed=imgSize+cacheSize
     try{imgDir.deleteRecursively();ctx.cacheDir.deleteRecursively()
      imgCache.clear()}catch(e:Exception){}
     refresh++
     Toast.makeText(ctx,"Cache cleared: "+fmtSize(freed)+" freed",
      Toast.LENGTH_LONG).show()},
    shape=RoundedCornerShape(18.dp)){
    Text("Clear image cache",color=Ink,fontSize=13.sp)}
   OutlinedButton(onClick={
     val freed=imgSize+cacheSize+catalogSize
     try{imgDir.deleteRecursively();ctx.cacheDir.deleteRecursively()
      catalogFile.delete();imgCache.clear()}catch(e:Exception){}
     catalogSourceState.value="Bundled catalog (saved catalog cleared)"
     refresh++
     Toast.makeText(ctx,"All cache cleared: "+fmtSize(freed)+
      " freed. The catalog downloads again when online.",
      Toast.LENGTH_LONG).show()},
    shape=RoundedCornerShape(18.dp)){
    Text("Clear all cache",color=Color(0xFFFF453A),fontSize=13.sp)}}}}

// ---- Developed by Gyan: animated gradient shine credit ----
// Smooth moving gradient inside the name. Battery saver / performance
// mode stops the motion and shows a still gradient instead (no lag).
@Composable fun AnimatedDeveloperCredit(){
 val colors=listOf(Color(0xFF0A84FF),Color(0xFF64D2FF),Color(0xFFBF5AF2),
  Color(0xFFFF375F),Color(0xFFFF9F0A),Color(0xFF0A84FF))
 val brush=if(animationsOff()){
  androidx.compose.ui.graphics.Brush.linearGradient(colors)
 }else{
  val t=androidx.compose.animation.core.rememberInfiniteTransition(
   label="gyanShine")
  val x by t.animateFloat(0f,900f,
   androidx.compose.animation.core.infiniteRepeatable(
    androidx.compose.animation.core.tween(2800,
     easing=androidx.compose.animation.core.LinearEasing),
    androidx.compose.animation.core.RepeatMode.Restart),label="gyanShineX")
  androidx.compose.ui.graphics.Brush.linearGradient(colors,
   start=androidx.compose.ui.geometry.Offset(x-450f,0f),
   end=androidx.compose.ui.geometry.Offset(x,0f))}
 Row(verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.AutoAwesome,"Developed by Gyan",tint=Accent,
   modifier=Modifier.size(18.dp))
  Text("  Developed by ",color=Dim,fontSize=15.sp,
   fontWeight=FontWeight.SemiBold)
  Text("Gyan",fontSize=19.sp,fontWeight=FontWeight.ExtraBold,
   style=androidx.compose.ui.text.TextStyle(brush=brush))}}
