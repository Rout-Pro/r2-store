package com.gyan.r2store

// R2 Store v2.1.0 additions. English UI only. Local/on-device unless the
// catalog says otherwise; no server data is invented.

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.work.*
import java.util.concurrent.TimeUnit

// ---- shared v2.1.0 state (font size, update interval, notifications) ----
val fontSizeNameState=mutableStateOf("Default") // Small/Default/Large/Extra large
val fontScaleState=mutableStateOf(1f)
val updateIntervalState=mutableStateOf("12h") // 6h/12h/24h/weekly/off
val notifPrefsState=mutableStateMapOf<String,Boolean>()

val NOTIF_TYPES=listOf(
 Triple("notifUpdates","App updates",
  "When an installed app (or a catalog app with a new version) has an update."),
 Triple("notifNewApps","New apps",
  "When a new app is added to the R2 Store catalog."),
 Triple("notifWishlist","Wishlist reminders",
  "Wishlist update alerts and the wishlist reminders you schedule."),
 Triple("notifChangelog","What's-new text",
  "Include each app's what's-new (changelog) text inside update notifications."),
 Triple("notifStore","R2 Store updates",
  "When a newer version of R2 Store itself is available."))

fun fontScaleFor(name:String):Float=when(name){
 "Small"->0.9f; "Large"->1.25f; "Extra large"->1.45f; else->1f}

fun notifPrefEnabled(ctx:Context,key:String):Boolean=
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
  .getBoolean(key,true)

// Called once from MainActivity.onCreate before setContent.
fun loadV21Prefs(ctx:Context){
 val prefs=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
 // Migrate the old large-text toggle: on = Large (the old +25%).
 val saved=prefs.getString("fontSize",null)
 val name=saved?:if(prefs.getBoolean("largeText",false))"Large" else "Default"
 fontSizeNameState.value=name; fontScaleState.value=fontScaleFor(name)
 largeTextState.value=name=="Large"||name=="Extra large"
 updateIntervalState.value=prefs.getString("updateInterval","12h")?:"12h"
 NOTIF_TYPES.forEach{(key,_,_)->notifPrefsState[key]=prefs.getBoolean(key,true)}}

fun setFontSize(ctx:Context,name:String){
 fontSizeNameState.value=name; fontScaleState.value=fontScaleFor(name)
 largeTextState.value=name=="Large"||name=="Extra large"
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE).edit()
  .putString("fontSize",name).putBoolean("largeText",largeTextState.value)
  .apply()}

fun intervalLabel(key:String):String=when(key){
 "6h"->"every 6 hours"; "24h"->"every 24 hours"
 "weekly"->"once a week"; "off"->"auto-check off"
 else->"every 12 hours"}

// (Re)schedule the periodic catalog check. replace=false at boot keeps the
// existing work (and its timer); replace=true after a settings change.
fun scheduleUpdateChecks(ctx:Context,key:String,replace:Boolean){
 val wm=WorkManager.getInstance(ctx)
 if(key=="off"){wm.cancelUniqueWork("r2store-updates");return}
 val (amount,unit)=when(key){
  "6h"->6L to TimeUnit.HOURS; "24h"->24L to TimeUnit.HOURS
  "weekly"->7L to TimeUnit.DAYS; else->12L to TimeUnit.HOURS}
 val req=PeriodicWorkRequestBuilder<UpdateWorker>(amount,unit)
  .setConstraints(Constraints.Builder()
   .setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
 wm.enqueueUniquePeriodicWork("r2store-updates",
  if(replace)ExistingPeriodicWorkPolicy.REPLACE
  else ExistingPeriodicWorkPolicy.KEEP,req)}

fun applyUpdateInterval(ctx:Context,key:String){
 updateIntervalState.value=key
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE).edit()
  .putString("updateInterval",key).apply()
 scheduleUpdateChecks(ctx,key,true)}

// ---- 4. Font size setting ----
@Composable fun FontSizeCard(){
 val ctx=LocalContext.current
 V20Card(Icons.Filled.TextFields,"Font size"){
  Text("Text size across R2 Store, on top of your phone font size. "+
   "Large is the old large-text setting (+25%). Saved on this device.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(10.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   listOf("Small","Default","Large","Extra large").forEach{name->
    Chip(name,fontSizeNameState.value==name){setFontSize(ctx,name)
     Toast.makeText(ctx,"Font size: "+name,Toast.LENGTH_SHORT).show()}}}
  Text("Preview: R2 Store apps by Gyan.",color=Ink,fontSize=15.sp,
   modifier=Modifier.padding(top=10.dp))}}

// ---- 3. Update check interval setting ----
@Composable fun UpdateIntervalCard(){
 val ctx=LocalContext.current
 V20Card(Icons.Filled.Schedule,"Update check interval"){
  Text("How often R2 Store checks the catalog in the background for "+
   "app updates, new apps and store updates. Android may delay a check "+
   "to save battery. Off stops background checks; Check now and the "+
   "check on opening the app still work. Saved on this device.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(10.dp))
  LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   items(listOf("6h" to "6 hours","12h" to "12 hours",
    "24h" to "24 hours","weekly" to "Weekly","off" to "Off")){(key,label)->
    Chip(label,updateIntervalState.value==key){applyUpdateInterval(ctx,key)
     Toast.makeText(ctx,if(key=="off")
       "Background update checks turned off"
      else "Update check: "+intervalLabel(key),Toast.LENGTH_SHORT).show()}}}}}

// ---- 8. Notification preferences per type ----
@Composable fun NotificationPrefsCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 V20Card(Icons.Filled.Notifications,"Notification preferences"){
  Text("Choose which R2 Store notifications you get. These control the "+
   "local background check on this phone; instant server push (FCM) "+
   "is NOT CONFIGURED. Saved on this device.",
   color=Dim,fontSize=13.sp)
  NOTIF_TYPES.forEach{(key,title,desc)->
   Row(Modifier.padding(top=10.dp),verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f)){
     Text(title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
     Text(desc,color=Dim,fontSize=12.sp)}
    Switch(checked=notifPrefsState[key]?:true,onCheckedChange={on->
     notifPrefsState[key]=on;prefs.edit().putBoolean(key,on).apply()},
     colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,
      checkedTrackColor=Green))}}}}

// ---- 6. Recently updated section (Home) ----
@Composable fun RecentlyUpdatedSection(apps:List<StoreApp>,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,
 onOpen:(StoreApp)->Unit,onAction:(StoreApp)->Unit,
 wishlist:Set<String>,onWish:(StoreApp)->Unit,
 localCounts:Map<String,Int>){
 if(apps.isEmpty())return
 val sorted=apps.sortedWith(
  compareByDescending<StoreApp>{a->a.history.maxOfOrNull{it.date}?:""}
   .thenBy{it.name})
 Row(Modifier.padding(20.dp,16.dp,20.dp,2.dp),
  verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.Update,"Recently updated",tint=Accent,
   modifier=Modifier.size(20.dp))
  Text("  Recently updated",color=Ink,fontSize=20.sp,
   fontWeight=FontWeight.Bold)}
 Text("Latest catalog update first, by the version-history date in the catalog. Tap an app to open it.",
  color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))
 sorted.forEach{a->
  val latest=a.history.maxByOrNull{it.date}
  if(latest!=null)Text(a.name+" "+latest.version+"  •  "+latest.date,
   color=Accent,fontSize=12.sp,fontWeight=FontWeight.SemiBold,
   modifier=Modifier.padding(start=24.dp,end=20.dp,top=8.dp))
  AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
   a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}

// ---- 7. Size compare graph (all catalog apps) ----
@Composable fun SizeCompareCard(apps:List<StoreApp>,onOpen:(StoreApp)->Unit){
 if(apps.isEmpty())return
 val rows=apps.sortedByDescending{it.sizeBytes}
 val maxSize=rows.maxOfOrNull{it.sizeBytes}?:1L
 val total=rows.sumOf{it.sizeBytes}
 V20Card(Icons.Filled.BarChart,"App sizes compared"){
  Text("Download size of every app in the catalog, biggest first. "+
   "Total for all "+rows.size+" apps: "+fmtSize(total)+
   ". These are catalog download sizes, not installed sizes. Tap an app to open it.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(8.dp))
  rows.forEach{a->
   Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
    .pressScale().clickable{onOpen(a)}.padding(vertical=5.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     AppIcon(a,32);Spacer(Modifier.width(10.dp))
     Text(a.name+"  "+a.versionName,color=Ink,fontSize=13.sp,
      fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
     Text(fmtSize(a.sizeBytes),color=Ink,fontSize=13.sp,
      fontWeight=FontWeight.SemiBold)}
    Spacer(Modifier.height(5.dp))
    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
     .background(Card2)){
     Box(Modifier.fillMaxWidth(
       if(maxSize>0)(a.sizeBytes.toFloat()/maxSize).coerceIn(0.03f,1f)
       else 0.03f)
      .fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(Accent))}}}}}

// ---- 5. Tag chips on the detail page (tap = search that tag) ----
@Composable fun TagsSection(a:StoreApp,onTag:(String)->Unit){
 if(a.tags.isEmpty())return
 Column(Modifier.padding(horizontal=20.dp)){
  Text("Tags",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
   modifier=Modifier.padding(top=22.dp,bottom=4.dp))
  Text("Tap a tag to search R2 Store for it.",color=Dim,fontSize=12.sp)
  Spacer(Modifier.height(8.dp))
  LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   items(a.tags){tag->Chip("#"+tag){onTag(tag)}}}}}

// ---- 9. Reset store settings (keeps user data) ----
fun resetStoreSettings(ctx:Context){
 val prefs=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
 val edit=prefs.edit()
 listOf("themeMode","perfMode","batterySaver","highContrast","largeText",
  "fontSize","accent","wifiOnly","autoUpdate","dailyLimitMb","nightWifi",
  "updateInterval","favDevNotify").forEach{edit.remove(it)}
 NOTIF_TYPES.forEach{(key,_,_)->edit.remove(key)}
 edit.apply()
 perfModeState.value=false; batterySaverState.value=false
 highContrastState.value=false
 accentState.value=ACCENTS.first().second
 setFontSize(ctx,"Default")
 NOTIF_TYPES.forEach{(key,_,_)->notifPrefsState[key]=true}
 applyThemeMode(ctx,"Dark")
 applyUpdateInterval(ctx,"12h")
 cancelNightDownloads(ctx)}

@Composable fun ResetSettingsCard(onReset:()->Unit){
 val ctx=LocalContext.current
 var confirm by remember{mutableStateOf(false)}
 V20Card(Icons.Filled.RestartAlt,"Reset store settings"){
  Text("Reset appearance, notification and download settings to their "+
   "defaults: dark theme, default font size and accent, animations on, "+
   "12-hour update checks, all notification types on, Wi-Fi-only / "+
   "auto-update / daily limit / night downloads off.",
   color=Dim,fontSize=13.sp)
  Text("Kept, not deleted: wishlist, ratings, reviews, app notes, "+
   "downloaded files, search history, your profile, PINs and any "+
   "backend keys you entered.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(12.dp))
  OutlinedButton(onClick={confirm=true},shape=RoundedCornerShape(18.dp)){
   Text("Reset settings",color=Color(0xFFFF453A),fontSize=13.sp)}}
 if(confirm)Dialog(onDismissRequest={confirm=false}){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
   .background(Card).border(1.dp,Line,RoundedCornerShape(26.dp))
   .padding(22.dp)){
   Text("Reset store settings?",color=Ink,fontSize=18.sp,
    fontWeight=FontWeight.Bold)
   Text("Appearance, notification and download settings go back to "+
    "defaults. Your wishlist, ratings, reviews, notes, downloaded "+
    "files, profile and PINs are kept. Some Profile cards refresh "+
    "when you reopen Profile.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=10.dp))
   Row{
    OutlinedButton(onClick={confirm=false},shape=RoundedCornerShape(18.dp)){
     Text("Cancel",color=Ink)}
    Spacer(Modifier.width(10.dp))
    Button(onClick={confirm=false;resetStoreSettings(ctx);onReset()
      Toast.makeText(ctx,"Store settings reset to defaults",
       Toast.LENGTH_SHORT).show()},
     colors=ButtonDefaults.buttonColors(
      containerColor=Color(0xFFFF453A),contentColor=Color.White),
     shape=RoundedCornerShape(18.dp)){
     Text("Reset settings",fontWeight=FontWeight.SemiBold)}}}}}

// ---- 10. About R2 Store ----
@Composable fun AboutCard(apps:List<StoreApp>){
 val ctx=LocalContext.current
 var show by remember{mutableStateOf(false)}
 V20Card(Icons.Filled.Info,"About R2 Store"){
  Text("R2 Store v"+STORE_VN+" (versionCode "+STORE_VC+") by Gyan. "+
   "What this store is, its permanent download link and where the "+
   "catalog comes from.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(12.dp))
  Button(onClick={show=true},modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
   shape=RoundedCornerShape(18.dp)){
   Text("About R2 Store",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}
 if(show)Dialog(onDismissRequest={show=false}){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
   .background(Card).border(1.dp,Line,RoundedCornerShape(26.dp))
   .verticalScroll(rememberScrollState()).padding(22.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Filled.Storefront,"About R2 Store",tint=Accent,
     modifier=Modifier.size(26.dp))
    Text("  R2 Store",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold)}
   Text("Version "+STORE_VN+" (versionCode "+STORE_VC+")  •  Developer: Gyan",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))
   Text("R2 Store is Gyan's own app store: "+apps.size+" app(s) by Gyan "+
    "with direct APK downloads, a safety check (size, SHA-256, "+
    "signature, permissions) before every install, update checks, "+
    "wishlist, ratings and reviews on this device, and a black "+
    "liquid-glass design. Android asks once to allow installs from "+
    "R2 Store; you confirm every install yourself.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))
   Text("Permanent download link",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=14.sp,modifier=Modifier.padding(top=14.dp))
   Text(STORE_LINK,color=Accent,fontSize=12.sp,
    modifier=Modifier.padding(top=4.dp))
   Text("Catalog source",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=14.sp,modifier=Modifier.padding(top=14.dp))
   Text(CATALOG_URL,color=Accent,fontSize=12.sp,
    modifier=Modifier.padding(top=4.dp))
   Text("Publishing flow: a new app or update is uploaded to its "+
    "GitHub release and added to the catalog file. R2 Store checks "+
    "that catalog on open and on a schedule, so the new app appears "+
    "in the store and installed apps show an update banner, an "+
    "Updates-tab entry and a notification automatically — no store "+
    "update needed for catalog changes.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
   Text("Reviews & downloads backend",color=Ink,
    fontWeight=FontWeight.SemiBold,fontSize=14.sp,
    modifier=Modifier.padding(top=14.dp))
   Text(backendStatusText(),color=Dim,fontSize=13.sp,
    modifier=Modifier.padding(top=4.dp))
   Text("Instant server push (Firebase Cloud Messaging): NOT "+
    "CONFIGURED. Update checks run locally on this phone "+
    "("+intervalLabel(updateIntervalState.value)+").",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
   Spacer(Modifier.height(16.dp))
   Row{
    Button(onClick={val cm=ctx.getSystemService(ClipboardManager::class.java)
      cm.setPrimaryClip(ClipData.newPlainText("R2 Store link",STORE_LINK))
      Toast.makeText(ctx,"Permanent link copied",Toast.LENGTH_SHORT).show()},
     colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
     shape=RoundedCornerShape(18.dp)){
     Text("Copy link",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
    Spacer(Modifier.width(10.dp))
    OutlinedButton(onClick={try{ctx.startActivity(
       Intent(Intent.ACTION_VIEW,Uri.parse(STORE_LINK))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
      catch(e:Exception){Toast.makeText(ctx,
       "No browser found to open the link",Toast.LENGTH_SHORT).show()}},
     shape=RoundedCornerShape(18.dp)){
     Text("Open link",color=Ink,fontSize=13.sp)}
    Spacer(Modifier.width(10.dp))
    TextButton(onClick={show=false}){
     Text("Close",color=Ink,fontSize=13.sp)}}}}}
