package com.gyan.r2store

// R2 Store v1.9.0 additions. English UI only. Everything here is local /
// on-device unless it says otherwise; no server data is invented.

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---- 1. Age rating (catalog field ageRating, developer-declared) ----
@Composable fun AgeBadge(a:StoreApp){
 Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Card2)
  .border(1.dp,LineStrong,RoundedCornerShape(8.dp))
  .padding(horizontal=7.dp,vertical=2.dp)){
  Text(a.ageRating.ifBlank{"Everyone"},color=Ink,fontSize=10.sp,
   fontWeight=FontWeight.Bold)}}

// ---- 2. Data safety page section (catalog dataSafety, developer-declared) ----
@Composable fun DataSafetyCard(a:StoreApp){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.PrivacyTip,"Data safety",tint=Green,
    modifier=Modifier.size(20.dp))
   Text("  Data safety",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
   Spacer(Modifier.weight(1f));AgeBadge(a)}
  Text("Age rating: "+a.ageRating.ifBlank{"Everyone"}+
   " (developer-declared in the catalog).",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
  Text("Data collected",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp,
   modifier=Modifier.padding(top=10.dp))
  Text(a.dsCollected.ifBlank{
    "Not declared in the catalog yet. The developer has not published a "+
    "data-safety declaration for this app."},
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=2.dp))
  Text("Data shared",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp,
   modifier=Modifier.padding(top=10.dp))
  Text(a.dsShared.ifBlank{
    "Not declared in the catalog yet. The developer has not published a "+
    "data-safety declaration for this app."},
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=2.dp))
  if(a.dsNote.isNotBlank()){
   Text("Developer note",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp,
    modifier=Modifier.padding(top=10.dp))
   Text(a.dsNote,color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=2.dp))}
  Text("Permissions",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp,
   modifier=Modifier.padding(top=10.dp))
  if(a.permissions.isNotEmpty()){
   Text("Listed in the catalog for this app:",color=Dim,fontSize=13.sp,
    modifier=Modifier.padding(top=2.dp))
   permissionLines(a.permissions).forEach{line->
    Text("•  "+line,color=Ink,fontSize=13.sp,modifier=Modifier.padding(top=3.dp))}}
  else Text("No permission list is published in the catalog for this app. "+
   "Before you install, R2 Store reads the real permission list from the "+
   "downloaded APK and shows it in plain English in the safety check, so "+
   "you can cancel if anything looks wrong.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=2.dp))
  Text("This section is developer-declared by "+a.dev+" in the R2 Store "+
   "catalog. It is not independently audited. R2 Store itself does not "+
   "collect your data on a server: ratings, reviews, wishlist and history "+
   "stay on this phone unless you set up your own backend in Profile.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=10.dp))}}

// ---- 3. Fuzzy search (edit distance + subsequence, spelling tolerant) ----
fun editDistance(a:String,b:String):Int{
 if(a==b)return 0
 if(a.isEmpty())return b.length
 if(b.isEmpty())return a.length
 var prev=IntArray(b.length+1){it}
 var cur=IntArray(b.length+1)
 for(i in 1..a.length){
  cur[0]=i
  for(j in 1..b.length){
   val cost=if(a[i-1]==b[j-1])0 else 1
   cur[j]=minOf(prev[j]+1,cur[j-1]+1,prev[j-1]+cost)}
  val t=prev;prev=cur;cur=t}
 return prev[b.length]}

fun isSubsequence(needle:String,hay:String):Boolean{
 var i=0
 for(c in hay){if(i<needle.length&&c==needle[i])i++}
 return i==needle.length}

// Score for one query token against one word; -1 = no match.
fun fuzzyTokenScore(token:String,word:String):Int{
 if(token.isBlank()||word.isBlank())return -1
 if(word==token)return 100
 if(word.startsWith(token))return 80
 if(word.contains(token))return 70
 if(isSubsequence(token,word))return 55
 val maxDist=when{token.length<=3->1;token.length<=6->2;else->3}
 val d=editDistance(token,word)
 if(d<=maxDist)return 50-d*8
 // Also allow a typo against the start of a longer word ("blee" vs "bluetooth"
 // is not a match, but "bluetoth" vs "bluetooth" is handled above).
 if(word.length>token.length){
  val d2=editDistance(token,word.substring(0,token.length))
  if(d2<=1)return 40}
 return -1}

// Whole-query score for an app; -1 = no match. Every token must match some
// word in name / short line / category / developer.
fun fuzzyScore(a:StoreApp,query:String):Int{
 val q=query.trim().lowercase()
 if(q.isBlank())return 0
 val hay=(a.name+" "+a.sub+" "+a.cat+" "+a.dev+" "+
  a.tags.joinToString(" ")).lowercase()
 if(hay.contains(q))return 200
 val words=hay.split(Regex("[^a-z0-9]+")).filter{it.isNotBlank()}
 val tokens=q.split(Regex("[^a-z0-9]+")).filter{it.isNotBlank()}
 if(tokens.isEmpty())return -1
 var total=0
 for(t in tokens){
  val best=words.maxOfOrNull{fuzzyTokenScore(t,it)}?:-1
  if(best<0)return -1
  total+=best}
 return total}

fun exactSearchMatch(a:StoreApp,query:String):Boolean{
 val q=query.trim()
 return q.isBlank()||(a.name+" "+a.sub+" "+a.cat+" "+a.dev+" "+
  a.tags.joinToString(" ")).contains(q,true)}

// ---- 4. Recently viewed (persisted, Home section) ----
@Composable fun RecentlyViewedSection(recent:List<StoreApp>,
 onOpen:(StoreApp)->Unit,onClear:()->Unit,installed:(StoreApp)->Int,
 downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,
 wishlist:Set<String>,onWish:(StoreApp)->Unit,localCounts:Map<String,Int>){
 if(recent.isEmpty())return
 Row(Modifier.padding(20.dp,16.dp,20.dp,2.dp),
  verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.History,"Recently viewed",tint=Accent,
   modifier=Modifier.size(20.dp))
  Text("  Recently viewed",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold)
  Spacer(Modifier.weight(1f))
  OutlinedButton(onClick=onClear,shape=RoundedCornerShape(16.dp),
   contentPadding=PaddingValues(horizontal=12.dp,vertical=4.dp)){
   Text("Clear",color=Ink,fontSize=12.sp)}}
 Text("Apps you opened recently on this phone. Tap to open again.",
  color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))
 recent.forEach{a->
  AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
   a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}

// ---- 5. Daily download limit (MB per day, 0 = off, resets next day) ----
fun todayKey():String=
 SimpleDateFormat("yyyy-MM-dd",Locale.ENGLISH).format(Date())

fun dailyLimitMb(ctx:Context):Int=
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
  .getInt("dailyLimitMb",0)

fun dailyUsedBytes(ctx:Context):Long{
 val prefs=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
 return if(prefs.getString("dailyDate","")==todayKey())
  prefs.getLong("dailyBytes",0L) else 0L}

fun recordDailyBytes(ctx:Context,n:Long){
 if(n<=0)return
 val prefs=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
 val used=if(prefs.getString("dailyDate","")==todayKey())
  prefs.getLong("dailyBytes",0L) else 0L
 prefs.edit().putString("dailyDate",todayKey())
  .putLong("dailyBytes",used+n).apply()}

// Null when the download may proceed; otherwise the message to show.
fun dailyLimitBlockMessage(ctx:Context,appName:String,appSize:Long):String?{
 val limitMb=dailyLimitMb(ctx)
 if(limitMb<=0)return null
 val limitBytes=limitMb.toLong()*1_000_000L
 val used=dailyUsedBytes(ctx)
 if(used+appSize<=limitBytes)return null
 return "Daily download limit reached: you set "+limitMb+" MB per day in "+
  "Profile, and "+fmtSize(used)+" is already downloaded today. "+
  appName+" needs "+fmtSize(appSize)+", so this download is blocked. "+
  "The limit resets tomorrow, or raise/remove it in Profile "+
  "(Daily download limit, 0 = off)."}

@Composable fun DailyLimitCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var draft by remember{mutableStateOf(
  prefs.getInt("dailyLimitMb",0).let{if(it>0)it.toString() else ""})}
 var refresh by remember{mutableStateOf(0)}
 val limitMb=remember(refresh){prefs.getInt("dailyLimitMb",0)}
 val used=remember(refresh){dailyUsedBytes(ctx)}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.DataUsage,"Daily download limit",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Daily download limit",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text("Cap how much R2 Store downloads per day (app downloads and "+
   "updates, including night downloads). Downloads that would pass the "+
   "cap are blocked with a message. The counter resets at midnight. "+
   "Set 0 (or leave empty) for no limit. Saved on this device.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Text(if(limitMb>0)
    "Limit: "+limitMb+" MB/day  •  Downloaded today: "+fmtSize(used)+
    " of "+fmtSize(limitMb.toLong()*1_000_000L)
   else "Limit: off  •  Downloaded today: "+fmtSize(used),
   color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp,
   modifier=Modifier.padding(top=10.dp))
  if(limitMb>0)LinearProgressIndicator(
   progress={(used.toFloat()/(limitMb.toLong()*1_000_000L))
    .coerceIn(0f,1f)},
   color=Accent,trackColor=Card2,
   modifier=Modifier.fillMaxWidth().padding(top=8.dp)
    .clip(RoundedCornerShape(3.dp)))
  Spacer(Modifier.height(12.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   OutlinedTextField(value=draft,
    onValueChange={draft=it.filter{c->c.isDigit()}.take(6)},
    placeholder={Text("MB per day (0 = off)",color=Dim)},singleLine=true,
    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
    modifier=Modifier.weight(1f),
    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,
     unfocusedTextColor=Ink,focusedBorderColor=Accent,
     unfocusedBorderColor=LineStrong))
   Spacer(Modifier.width(10.dp))
   Button(onClick={val v=draft.toIntOrNull()?:0
     prefs.edit().putInt("dailyLimitMb",v).apply();refresh++
     Toast.makeText(ctx,if(v>0)
       "Daily download limit set: "+v+" MB/day. Downloaded today so far: "+
       fmtSize(dailyUsedBytes(ctx))+"."
      else "Daily download limit turned off.",
      Toast.LENGTH_LONG).show()},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,
     contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Text("Save",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}
  Row(Modifier.padding(top=10.dp).horizontalScroll(rememberScrollState()),
   horizontalArrangement=Arrangement.spacedBy(8.dp)){
   listOf(0,100,500,1000,2000).forEach{preset->
    Chip(if(preset==0)"Off" else preset.toString()+" MB",limitMb==preset){
     draft=if(preset==0)"" else preset.toString()
     prefs.edit().putInt("dailyLimitMb",preset).apply();refresh++
     Toast.makeText(ctx,if(preset>0)
       "Daily download limit set: "+preset+" MB/day."
      else "Daily download limit turned off.",Toast.LENGTH_SHORT).show()}}}}}

// ---- 6. Wishlist update reminder (from the 12-hour worker) ----
fun postWishlistNotification(ctx:Context,wishUpdates:List<StoreApp>){
 if(wishUpdates.isEmpty())return
 val nm=ctx.getSystemService(NotificationManager::class.java)
 nm.createNotificationChannel(NotificationChannel("updates","App updates",
  NotificationManager.IMPORTANCE_DEFAULT))
 val first=wishUpdates.first()
 val intent=Intent(ctx,MainActivity::class.java)
  .putExtra("tab",0).putExtra("appId",first.id)
  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
 val pi=PendingIntent.getActivity(ctx,45,intent,
  PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 val lines=wishUpdates.take(4).map{
  it.name+" "+it.versionName+" is now available"+
   if(it.whatsNew.isNotBlank())" — What's new: "+it.whatsNew.take(140) else ""}
 val text=lines.joinToString("\n")+
  if(wishUpdates.size>4)"\n…and "+(wishUpdates.size-4)+" more wishlist app(s)." else ""
 nm.notify(44,NotificationCompat.Builder(ctx,"updates")
  .setSmallIcon(android.R.drawable.stat_sys_download_done)
  .setContentTitle(if(wishUpdates.size==1)
    "Wishlist update: "+first.name
   else wishUpdates.size.toString()+" wishlist apps updated")
  .setContentText(lines.first())
  .setStyle(NotificationCompat.BigTextStyle().bigText(text))
  .setContentIntent(pi).setAutoCancel(true).build())}

// ---- 7. Store changelog page (Profile / Updates) ----
val STORE_CHANGELOG=listOf(
 "3.1.0" to "Flagship UI polish: the expanding capsule dock now uses heavy opaque frosted glass with a soft scrim, so text scrolling behind the dock is never visible or readable; selected tab is a solid red pill with a smooth expand animation. Tighter flagship spacing and typography, richer hero, card-style app rows, solid-red selected chips and smoother screen entry animation across Home, Search, Apps, Updates and You. All features, one-tap install and stable signing stay.",
 "3.0.1" to "Proper fix round: compact Play-Store rows everywhere (56dp icon, one-line name, rating/size/age/Free on one line, small Install pill — no vertical FREE badge, no huge spacing); the expanding capsule dock is back (selected tab expands with its label); clean hero with no PREVIEW graphic; compact announcement. Install/update root-cause fixes: RoutX (com.termux) is now visible to update detection, Updates rows install a finished download instead of re-downloading it, pending installs survive the app being killed and open by themselves when you return, storage warning only when the download truly cannot fit, installer permission grants go to this phone's real installer app, ready-to-install alerts post directly without a foreground-service start, self-update accepts signer continuity if the catalog lags the permanent file, signature mismatches are explained before install, and Updates has an Install check card for the phone settings that can block installs.",
 "3.0.0" to "Play-Store-system redesign in R2 black and red: top bar with R2 mark, real update and notification badge pills and profile avatar; Top charts, Premium, Kids and Categories chips; hero event banner with its app row and Install pill; Suggested for you list rows with rating, size and age; charts, categories and collections sections; and bottom navigation For you, Apps, Search, Updates, You. App pages, search, updates, profile, one-tap install, island progress and stable signing all stay. Only real catalog apps are shown, with honest ratings and counts.",
 "2.5.2" to "Stable signing fix: R2 Store is now signed with one permanent release key, so every future update installs over the top from inside the store. One time only: if updating from 2.5.1 or older fails with a package conflict, uninstall the old R2 Store once and install 2.5.2; after that, updates work normally. Install is truly one tap: even if you leave R2 Store while downloading, the install screen opens by itself when the download finishes (or a ready-to-install notification opens it), with no second Install tap.",
 "2.5.1" to "New black minimal red R2 Store icon (red bag mark on black) with a matching black and red splash screen and header logo. Everything from 2.5.0 stays the same.",
 "2.5.0" to "Download queue popup removed. Download progress now shows on the island / status bar notification (R2 icon, percent, app name, Pause and Cancel). One tap on Install or Update is enough: after the download the safety check runs automatically and Android opens the install screen by itself. Fixed installs that were blocked by a version-name mismatch (Iris) and zip apps (AGENT X). R2 Store updates are clearly shown on Home, Updates, Profile and the header. New OP R2 bag launcher icon and a morphing splash screen (pill expands to full screen, R2 Store logo, Apps by Gyan).",
 "2.4.0" to "Ultra-polished UI: fixed header with a smaller professional search bar, compact announcement, clean App of the day with no cropped banner, lighter cards with softer borders, small category chips, cleaner dock (label only on the selected tab), smoother scrolling, uniform rounded app icons, small professional buttons and consistent spacing.",
 "2.3.1" to "Fixed top bar: the R2 Store header and the search bar now stay pinned at the top while you scroll, with a smaller, more professional compact search bar. Applied on Home, Search, Apps, Updates and Profile.",
 "2.3.0" to "Cleaner Play-Store-style app pages: banner no longer "+
  "cropped, full-width Install button, Uninstall and Open after "+
  "installing, heart-only wishlist beside the app name, safety and "+
  "permissions on their own page, What's new moved up, small "+
  "two-row related apps you swipe sideways, rating after install, "+
  "professional grouped Profile with Dark / Light / System theme on "+
  "top, and fixes for doubled text while scrolling and the dock "+
  "covering the keyboard.",
 "2.2.0" to "Update calendar with expected dates estimated from release "+
  "history (not a promise), download priority reorder in the queue, "+
  "home-screen search widget, icon badge for updates where the launcher "+
  "supports it, offline catalog date, support link, privacy policy and "+
  "terms pages, uninstall shortcut on app pages, and clear cache.",
 "2.1.0" to "Pinch zoom in the fullscreen screenshot viewer (pan and "+
  "double-tap to reset), Pause all / Resume all downloads in the "+
  "download queue, update-check interval setting (6h / 12h / 24h / "+
  "weekly / off), font size setting (Small to Extra large), tag "+
  "search with tappable tag chips on app pages, Recently updated on "+
  "Home, app-size compare graph for the whole catalog, notification "+
  "preferences per type, reset store settings (keeps wishlist, "+
  "ratings, notes and downloads) and an About R2 Store page.",
 "2.0.0" to "App of the day on Home, download history search, app "+
  "language list and compatibility check (Android version, processor, "+
  "storage) on every app page, update download size shown before you "+
  "update, dark/light/system theme, wishlist reminder on a date you "+
  "pick, developer announcement banner from the catalog, QR code "+
  "scanning with the camera, and a performance mode for slower phones.",
 "1.9.0" to "Age rating and Data safety section on every app page "+
  "(developer-declared in the catalog), spelling-tolerant fuzzy search "+
  "with a \"Showing results for\" hint, Recently viewed on Home, daily "+
  "download limit in Profile, wishlist update reminders from the "+
  "12-hour check, this store changelog, a Quick Settings tile, "+
  "long-press app shortcuts (Updates, Search, My Apps) and a feedback "+
  "form saved on this phone (feedback server NOT CONFIGURED).",
 "1.8.0" to "Fullscreen screenshot viewer / trailer page, FREE badge, "+
  "Recommended for you, download calendar, app health check, quick-"+
  "install home-screen widget, app notes, developer page, store tour.",
 "1.7.0" to "App request form, beta testing channel, app news on Home, "+
  "download speed test, battery saver, icon packs, gift this app, "+
  "local store statistics, other-devices compare, help FAQ.",
 "1.6.0" to "App collections, night Wi-Fi downloads, storage warning, "+
  "installed-size graph, update history log, favourite developer, "+
  "search filters, offline install, optional store PIN, share cards.",
 "1.5.0" to "Install-all bundle, backup installed list, download resume "+
  "with HTTP Range, permission detail in the safety check, changelog "+
  "notifications, featured rotation, updates widget, large text / high "+
  "contrast, local crash report.",
 "1.4.0" to "Supabase backend setup guide (your own project, keys in "+
  "app only), real R2 BLE screenshot, new-app notifications, voice "+
  "search, app compare, Wi-Fi only downloads, parental PIN, store "+
  "self-update banner.",
 "1.3.0" to "Related apps, top charts, download queue, storage cleaner, "+
  "verified developer badge, video preview support, auto-update opt-in, "+
  "local profile, backend-ready ratings client (NOT CONFIGURED).",
 "1.2.0" to "Developer publish panel, on-device rating/review, honest "+
  "download counts, wishlist, offline catalog/image cache, glass accent "+
  "colours, QR share, safety check before install. Delta updates are "+
  "not available; updates download the full APK.",
 "1.1.0" to "Banners and screenshots, honest \"New\" rating, 12-hour "+
  "update-check notifications, download speed/ETA, version history, "+
  "share, search suggestions and recent searches, My Apps.",
 "1.0.0" to "First release: app catalog with categories, direct APK "+
  "downloads with progress, install/update detection, profiles, black "+
  "liquid-glass design with expanding capsule dock.")

@Composable fun StoreChangelogCard(){
 var expanded by remember{mutableStateOf(false)}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.NewReleases,"What's new in R2 Store",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  What's new in R2 Store",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp,modifier=Modifier.weight(1f))
   Text("v"+STORE_VN,color=Accent,fontSize=13.sp,
    fontWeight=FontWeight.SemiBold)}
  Text("Store changelog, v1.0 to v2.5. You are on v"+STORE_VN+
   " (versionCode "+STORE_VC+").",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(10.dp))
  val shown=if(expanded)STORE_CHANGELOG else STORE_CHANGELOG.take(1)
  shown.forEach{(version,notes)->
   Column(Modifier.fillMaxWidth().padding(vertical=4.dp)
    .clip(RoundedCornerShape(16.dp)).background(Card2).padding(14.dp)){
    Text("R2 Store v"+version+
     if(version==STORE_VN)"  (this version)" else "",
     color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
    Text(notes,color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))}}
  Spacer(Modifier.height(8.dp))
  OutlinedButton(onClick={expanded=!expanded},
   shape=RoundedCornerShape(18.dp)){
   Text(if(expanded)"Show less"
    else "Show full changelog (v1.0 - v2.3)",color=Ink,fontSize=13.sp)}}}

// ---- 8. Quick Settings tile (opens Updates) ----
class StoreTileService:TileService(){
 override fun onStartListening(){
  super.onStartListening()
  try{qsTile?.apply{
   state=Tile.STATE_INACTIVE
   label="R2 Store"
   if(Build.VERSION.SDK_INT>=29)subtitle="Updates"
   updateTile()}}catch(e:Exception){}}
 override fun onClick(){
  super.onClick()
  val intent=Intent(this,MainActivity::class.java).putExtra("tab",3)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  try{
   if(Build.VERSION.SDK_INT>=34){
    val pi=PendingIntent.getActivity(this,21,intent,
     PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    startActivityAndCollapse(pi)}
   else @Suppress("DEPRECATION") startActivityAndCollapse(intent)}
  catch(e:Exception){
   try{startActivity(intent)}catch(e2:Exception){}}}}

// ---- 10. Feedback form (saved on device, share manually) ----
data class FeedbackEntry(val stars:Int,val text:String,val time:Long)

fun readFeedback(ctx:Context):List<FeedbackEntry>{
 val raw=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
  .getString("feedbackList","")?:""
 if(raw.isBlank())return emptyList()
 return try{val arr=JSONArray(raw)
  (0 until arr.length()).map{val o=arr.getJSONObject(it)
   FeedbackEntry(o.optInt("stars",0),o.optString("text"),
    o.optLong("time",0L))}}
 catch(e:Exception){emptyList()}}

fun writeFeedback(ctx:Context,list:List<FeedbackEntry>){
 val arr=JSONArray()
 list.forEach{val o=JSONObject();o.put("stars",it.stars)
  o.put("text",it.text);o.put("time",it.time);arr.put(o)}
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE).edit()
  .putString("feedbackList",arr.toString()).apply()}

@Composable fun FeedbackCard(){
 val ctx=LocalContext.current
 var stars by remember{mutableStateOf(0)}
 var draft by remember{mutableStateOf("")}
 var saved by remember{mutableStateOf(readFeedback(ctx))}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Feedback,"Feedback",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Feedback for R2 Store",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text("Rate R2 Store and write feedback. Feedback server: NOT "+
   "CONFIGURED — nothing is uploaded automatically. Entries are saved "+
   "on this phone only; use Share to send one to the developer yourself.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Row(Modifier.padding(vertical=8.dp)){
   for(i in 1..5)IconButton(onClick={stars=i}){
    Icon(if(i<=stars)Icons.Filled.Star else Icons.Filled.StarBorder,
     "$i star",tint=if(i<=stars)Color(0xFFFFD60A) else Dim,
     modifier=Modifier.size(32.dp))}}
  OutlinedTextField(value=draft,onValueChange={draft=it.take(1000)},
   placeholder={Text("What should improve? What do you like?",color=Dim)},
   modifier=Modifier.fillMaxWidth(),minLines=3,
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,
    unfocusedTextColor=Ink,focusedBorderColor=Accent,
    unfocusedBorderColor=LineStrong))
  Spacer(Modifier.height(10.dp))
  Button(onClick={
    if(stars==0&&draft.isBlank()){
     Toast.makeText(ctx,"Pick a star rating or write something first.",
      Toast.LENGTH_SHORT).show();return@Button}
    val entry=FeedbackEntry(stars,draft.trim(),System.currentTimeMillis())
    saved=listOf(entry)+saved;writeFeedback(ctx,saved)
    stars=0;draft=""
    Toast.makeText(ctx,"Feedback saved on this phone. Share it below to "+
     "send it to the developer (no feedback server yet).",
     Toast.LENGTH_LONG).show()},
   modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,
    contentColor=OnInk),
   shape=RoundedCornerShape(18.dp)){
   Text("Save feedback",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
  if(saved.isNotEmpty()){
   Text("Saved feedback ("+saved.size+")",color=Ink,
    fontWeight=FontWeight.SemiBold,fontSize=14.sp,
    modifier=Modifier.padding(top=14.dp,bottom=4.dp))
   saved.forEach{entry->
    Column(Modifier.fillMaxWidth().padding(vertical=4.dp)
     .clip(RoundedCornerShape(16.dp)).background(Card2).padding(14.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Text(if(entry.stars>0)"★".repeat(entry.stars) else "No rating",
       color=Color(0xFFFFD60A),fontSize=14.sp)
      Spacer(Modifier.weight(1f))
      Text(SimpleDateFormat("d MMM yyyy, h:mm a",Locale.ENGLISH)
       .format(Date(entry.time)),color=Dim,fontSize=11.sp)}
     if(entry.text.isNotBlank())Text(entry.text,color=Ink,fontSize=13.sp,
      modifier=Modifier.padding(top=4.dp))
     Row(Modifier.padding(top=6.dp)){
      TextButton(onClick={
       val body="R2 Store feedback (v"+STORE_VN+")\nRating: "+
        (if(entry.stars>0)entry.stars.toString()+" / 5" else "not rated")+
        "\n\n"+entry.text
       ctx.startActivity(Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain")
         .putExtra(Intent.EXTRA_TEXT,body),"Share feedback"))}){
       Icon(Icons.Filled.Share,"Share feedback",tint=Accent,
        modifier=Modifier.size(16.dp))
       Text("  Share",color=Accent,fontSize=13.sp)}
      TextButton(onClick={saved=saved-entry;writeFeedback(ctx,saved)
       Toast.makeText(ctx,"Feedback deleted from this phone.",
        Toast.LENGTH_SHORT).show()}){
       Text("Delete",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}}}
