package com.gyan.r2store

// R2 Store v1.8.0 additions. English UI only. Everything here is local /
// on-device unless it says otherwise; no server data is invented.

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---- 8. FREE badge (catalog price/free field, defaults to Free) ----
@Composable fun FreeBadge(a:StoreApp){
 val label=if(a.free||a.price.isBlank()||a.price.equals("Free",true))"FREE" else a.price
 Box(Modifier.clip(RoundedCornerShape(8.dp))
  .background(if(label=="FREE")Green else Accent)
  .padding(horizontal=7.dp,vertical=2.dp)){
  Text(label,color=Color.Black,fontSize=10.sp,fontWeight=FontWeight.Bold,
   maxLines=1,softWrap=false)}}

// ---- 1. Fullscreen screenshot viewer (swipe, counter, close) ----
@Composable fun ScreenshotViewer(images:List<String>,startIndex:Int,onClose:()->Unit){
 if(images.isEmpty())return
 val pager=rememberPagerState(initialPage=startIndex.coerceIn(0,images.size-1),
  pageCount={images.size})
 val scope=rememberCoroutineScope()
 var zoomed by remember{mutableStateOf(false)}
 LaunchedEffect(pager.currentPage){zoomed=false}
 Dialog(onDismissRequest=onClose,
  properties=DialogProperties(usePlatformDefaultWidth=false)){
  Box(Modifier.fillMaxSize().background(Color.Black)){
   HorizontalPager(state=pager,userScrollEnabled=!zoomed,
    modifier=Modifier.fillMaxSize()){page->
    ZoomableScreenshot(images[page],page==pager.currentPage){zoomed=it}}
   Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
    .padding(horizontal=16.dp,vertical=14.dp),
    verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Glass)
     .border(1.dp,LineStrong,RoundedCornerShape(14.dp))
     .padding(horizontal=12.dp,vertical=6.dp)){
     Text("${pager.currentPage+1} / ${images.size}",color=Ink,
      fontSize=13.sp,fontWeight=FontWeight.SemiBold)}
    Spacer(Modifier.weight(1f))
    IconButton(onClick=onClose,modifier=Modifier.clip(CircleShape)
     .background(Glass).border(1.dp,LineStrong,CircleShape)){
     Icon(Icons.Filled.Close,"Close viewer",tint=Ink)}}
   Row(Modifier.fillMaxWidth().align(Alignment.BottomCenter)
    .padding(horizontal=16.dp,vertical=18.dp),
    verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick={scope.launch{
      pager.animateScrollToPage((pager.currentPage-1).coerceAtLeast(0))}},
     enabled=pager.currentPage>0,
     modifier=Modifier.clip(CircleShape).background(Glass)
      .border(1.dp,LineStrong,CircleShape)){
     Icon(Icons.Filled.ArrowBack,"Previous screenshot",tint=Ink)}
    Spacer(Modifier.weight(1f))
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
     images.indices.forEach{i->
      Box(Modifier.size(if(i==pager.currentPage)9.dp else 7.dp)
       .clip(CircleShape)
       .background(if(i==pager.currentPage)Ink else Color(0x66FFFFFF)))}}
    Spacer(Modifier.weight(1f))
    IconButton(onClick={scope.launch{
      pager.animateScrollToPage((pager.currentPage+1).coerceAtMost(images.size-1))}},
     enabled=pager.currentPage<images.size-1,
     modifier=Modifier.clip(CircleShape).background(Glass)
      .border(1.dp,LineStrong,CircleShape)){
     Icon(Icons.Filled.ArrowForward,"Next screenshot",tint=Ink)}}
   Text(if(zoomed)"Drag to pan  •  double-tap to reset zoom"
    else "Pinch to zoom  •  double-tap to zoom  •  swipe for more",
    color=Dim,fontSize=11.sp,
    modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=76.dp))}}}

// Pinch zoom + pan + double-tap reset for one fullscreen screenshot.
// Zooming disables pager swiping (parent) so pan does not change page;
// swiping away resets this page back to 1x.
@Composable fun ZoomableScreenshot(url:String,isCurrent:Boolean,
 onZoomChange:(Boolean)->Unit){
 var scale by remember(url){mutableStateOf(1f)}
 var offset by remember(url){mutableStateOf(Offset.Zero)}
 var boxSize by remember{mutableStateOf(IntSize.Zero)}
 LaunchedEffect(isCurrent){if(!isCurrent){scale=1f;offset=Offset.Zero}}
 val state=rememberTransformableState{zoomChange,panChange,_->
  val newScale=(scale*zoomChange).coerceIn(1f,5f)
  scale=newScale
  val maxX=(boxSize.width*(newScale-1f)/2f).coerceAtLeast(0f)
  val maxY=(boxSize.height*(newScale-1f)/2f).coerceAtLeast(0f)
  offset=if(newScale<=1f)Offset.Zero else Offset(
   (offset.x+panChange.x).coerceIn(-maxX,maxX),
   (offset.y+panChange.y).coerceIn(-maxY,maxY))
  onZoomChange(newScale>1.01f)}
 Box(Modifier.fillMaxSize().onSizeChanged{boxSize=it}
  .transformable(state)
  .pointerInput(url,scale>1f){detectTapGestures(onDoubleTap={
   if(scale>1f){scale=1f;offset=Offset.Zero;onZoomChange(false)}
   else{scale=2.5f;onZoomChange(true)}})},
  contentAlignment=Alignment.Center){
  RemoteImage(url,Modifier.fillMaxSize().graphicsLayer(
   scaleX=scale,scaleY=scale,
   translationX=offset.x,translationY=offset.y),ContentScale.Fit)}}

// ---- 2. Smart recommendation (on-device only) ----
private data class Rec18(val app:StoreApp,val score:Int,val reason:String)
@Composable fun RecommendedSection(apps:List<StoreApp>,installed:(StoreApp)->Int,
 downloads:Map<String,Dl>,onOpen:(StoreApp)->Unit,onAction:(StoreApp)->Unit,
 wishlist:Set<String>,onWish:(StoreApp)->Unit,localCounts:Map<String,Int>){
 if(apps.isEmpty())return
 val catScore=mutableMapOf<String,Int>()
 apps.forEach{a->val v=installed(a)
  if(v>=0)catScore[a.cat]=(catScore[a.cat]?:0)+3
  if(a.id in wishlist)catScore[a.cat]=(catScore[a.cat]?:0)+2}
 val recs=apps.mapNotNull{a->val v=installed(a)
  if(v>=a.versionCode)return@mapNotNull null
  val update=v>=0
  val score=(catScore[a.cat]?:0)+(if(a.id in wishlist)4 else 0)+
   (if(update)5 else 0)+(if(a.featured)1 else 0)
  val reason=when{
   update->"Update available for an app already on this phone"
   a.id in wishlist->"You saved this in your Wishlist"
   (catScore[a.cat]?:0)>0->"Because you use or saved ${a.cat} apps on this phone"
   else->"From the catalog — install or save apps and this gets smarter"}
  Rec18(a,score,reason)}.sortedWith(
   compareByDescending<Rec18>{it.score}.thenBy{it.app.name}).take(3)
 Column{
  Row(Modifier.padding(20.dp,16.dp,20.dp,2.dp),
   verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.AutoAwesome,"Recommended for you",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Recommended for you",color=Ink,fontSize=20.sp,
    fontWeight=FontWeight.Bold)}
  Text("On-device recommendations only: based on installed apps, your "+
   "Wishlist and categories on this phone. Nothing is sent to a server.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))
  if(recs.isEmpty())
   Text("Every catalog app is installed and up to date on this phone, "+
    "so there is nothing new to recommend right now.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=8.dp))
  else recs.forEach{r->
   Text(r.reason,color=Accent,fontSize=12.sp,fontWeight=FontWeight.SemiBold,
    modifier=Modifier.padding(start=24.dp,end=20.dp,top=8.dp))
   AppCard(r.app,installed(r.app),downloads[r.app.id]?:Dl.Idle,
    {onOpen(r.app)},{onAction(r.app)},r.app.id in wishlist,
    {onWish(r.app)},localCounts[r.app.id]?:0)}}}

// ---- 3. Download calendar / grouped history ----
@Composable fun DownloadCalendarCard(){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 var selectedDay by remember{mutableStateOf<String?>(null)}
 val entries=remember(refresh){HistoryLog.read(ctx)}
 val dayFmt=remember{SimpleDateFormat("yyyy-MM-dd",Locale.ENGLISH)}
 val niceFmt=remember{SimpleDateFormat("EEEE, d MMMM yyyy",Locale.ENGLISH)}
 val byDay=entries.groupBy{dayFmt.format(Date(it.time))}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.CalendarMonth,"Download calendar",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Download calendar",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text("Your download, update and install history on this device, "+
   "grouped by date. Tap a day with a dot to see only that day.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(12.dp))
  // Last 28 days, 7 per row, dot = activity that day.
  val days=(27 downTo 0).map{back->
   Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,-back)}}
  days.chunked(7).forEach{week->
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    week.forEach{cal->
     val key=dayFmt.format(cal.time)
     val has=byDay.containsKey(key)
     val sel=selectedDay==key
     Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
      .background(if(sel)Ink else Card2)
      .border(1.dp,if(has)Accent else Line,RoundedCornerShape(12.dp))
      .clickable{if(has)selectedDay=if(sel)null else key}
      .padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally){
      Text(SimpleDateFormat("EEE",Locale.ENGLISH).format(cal.time),
       color=if(sel)OnInk else Dim,fontSize=9.sp)
      Text(cal.get(Calendar.DAY_OF_MONTH).toString(),
       color=if(sel)OnInk else Ink,fontSize=13.sp,
       fontWeight=FontWeight.SemiBold)
      Box(Modifier.size(5.dp).clip(CircleShape)
       .background(if(has)(if(sel)OnInk else Green)
        else Color.Transparent))}}}
   Spacer(Modifier.height(6.dp))}
  if(selectedDay!=null){
   Spacer(Modifier.height(4.dp))
   Row(verticalAlignment=Alignment.CenterVertically){
    Text(try{niceFmt.format(dayFmt.parse(selectedDay!!)!!)}
     catch(e:Exception){selectedDay!!},
     color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,
     modifier=Modifier.weight(1f))
    TextButton(onClick={selectedDay=null}){
     Text("Show all dates",color=Accent,fontSize=13.sp)}}}
  Spacer(Modifier.height(6.dp))
  if(entries.isEmpty())
   Text("No history yet. Downloads and updates will appear here by date.",
    color=Dim,fontSize=13.sp)
  else{
   val groups=if(selectedDay!=null)
     listOf(selectedDay!! to (byDay[selectedDay]?:emptyList()))
    else byDay.entries.sortedByDescending{it.key}.take(7)
     .map{it.key to it.value}
   groups.forEach{(day,list)->
    Text(try{niceFmt.format(dayFmt.parse(day)!!)}catch(e:Exception){day},
     color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp,
     modifier=Modifier.padding(top=10.dp,bottom=2.dp))
    list.forEach{e->
     Column(Modifier.fillMaxWidth().padding(vertical=3.dp)
      .clip(RoundedCornerShape(14.dp)).background(Card2).padding(12.dp)){
      Row{Text(e.event+" — "+e.app,color=Ink,
        fontWeight=FontWeight.SemiBold,fontSize=13.sp,
        modifier=Modifier.weight(1f))
       Text(SimpleDateFormat("h:mm a",Locale.ENGLISH).format(Date(e.time)),
        color=Dim,fontSize=11.sp)}
      Text(e.from+"  →  "+e.to,color=Dim,fontSize=12.sp)}}}
   if(selectedDay==null&&byDay.size>7)
    Text("+ "+(byDay.size-7)+" older date(s) saved in history.",
     color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=6.dp))}}}

// ---- 4. App health check ----
@Composable fun HealthCheckCard(apps:List<StoreApp>,onOpen:(StoreApp)->Unit){
 val ctx=LocalContext.current
 var runCount by remember{mutableStateOf(0)}
 var lastRun by remember{mutableStateOf(0L)}
 val rows=remember(apps,runCount){apps.map{a->a to installedVcOf(ctx,a.pkg)}}
 val upToDate=rows.count{it.second>=it.first.versionCode}
 val updates=rows.count{it.second in 0 until it.first.versionCode}
 val missing=rows.count{it.second<0}
 val free=freeSpaceBytes(ctx);val total=totalSpaceBytes(ctx)
 val dlBytes=remember(runCount){try{
  File(ctx.filesDir,"downloads").listFiles()?.sumOf{it.length()}?:0L
 }catch(e:Exception){0L}}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.HealthAndSafety,"App health check",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  App health check",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text("Checks every catalog app against this phone: up to date, "+
   "update available, or not installed — plus storage.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(12.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Button(onClick={runCount++;lastRun=System.currentTimeMillis()
     Toast.makeText(ctx,"Health check complete",Toast.LENGTH_SHORT).show()},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,
     contentColor=OnInk),shape=RoundedCornerShape(18.dp)){
    Icon(Icons.Filled.Refresh,"Run check",modifier=Modifier.size(16.dp))
    Text("  Run check",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   Spacer(Modifier.width(12.dp))
   Text(if(lastRun<=0)"Not run yet this session"
    else "Last run "+SimpleDateFormat("h:mm a",Locale.ENGLISH)
     .format(Date(lastRun)),color=Dim,fontSize=12.sp)}
  Spacer(Modifier.height(12.dp))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   Stat("Up to date","$upToDate")
   Stat("Updates","$updates")
   Stat("Not installed","$missing")
   Stat("Catalog apps","${apps.size}")}
  Spacer(Modifier.height(12.dp))
  Text("Storage: "+fmtSize(free)+" free of "+fmtSize(total)+
   "  •  Downloaded files in R2 Store: "+fmtSize(dlBytes),
   color=Dim,fontSize=12.sp)
  if(total>0){Spacer(Modifier.height(6.dp))
   LinearProgressIndicator(progress={1f-(free.toFloat()/total.toFloat())},
    color=Accent,trackColor=Card2,
    modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)))}
  Text("R2 Store itself: v"+STORE_VN+" (versionCode "+STORE_VC+")"+
   if(catalogStoreVc>STORE_VC)" — update to "+catalogStoreVn+" available"
   else " — up to date",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
  Spacer(Modifier.height(8.dp))
  rows.forEach{(a,v)->
   val status=when{v<0->"Not installed" to Dim
    v<a.versionCode->"Update available" to Color(0xFFFF9F0A)
    else->"Up to date" to Green}
   Row(Modifier.fillMaxWidth().padding(vertical=3.dp)
    .clip(RoundedCornerShape(16.dp)).background(Card2)
    .pressScale().clickable{onOpen(a)}.padding(12.dp),
    verticalAlignment=Alignment.CenterVertically){
    AppIcon(a,40);Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)){
     Text(a.name,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
     Text(if(v<0)"Catalog "+a.versionName+" (versionCode "+a.versionCode+")"
      else "Installed versionCode "+v+"  •  Catalog "+a.versionName+
       " (versionCode "+a.versionCode+")",color=Dim,fontSize=11.sp)}
    Box(Modifier.clip(RoundedCornerShape(10.dp))
     .background(status.second.copy(alpha=0.18f))
     .padding(horizontal=9.dp,vertical=4.dp)){
     Text(status.first,color=status.second,fontSize=11.sp,
      fontWeight=FontWeight.SemiBold)}}}
  Text("Tap any app to open its install page.",color=Dim,fontSize=11.sp,
   modifier=Modifier.padding(top=6.dp))}}

// ---- 6. Quick install widget card (pin request + honest label) ----
@Composable fun QuickWidgetCard(){
 val ctx=LocalContext.current
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Widgets,"Quick install widget",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Quick install widget",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text("A home-screen widget showing the next app to install or update. "+
   "Tap it to open that app's install page in R2 Store. Android always "+
   "asks you to confirm an install — no app can install silently, and "+
   "this widget does not pretend to.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(12.dp))
  Button(onClick={
    try{val mgr=AppWidgetManager.getInstance(ctx)
     if(mgr.isRequestPinAppWidgetSupported){
      val ok=mgr.requestPinAppWidget(
       ComponentName(ctx,QuickInstallWidget::class.java),null,null)
      Toast.makeText(ctx,if(ok)"Confirm on your home screen to add the widget"
       else "Your launcher did not accept the widget request. Long-press "+
        "the home screen, tap Widgets, then R2 Store.",
       Toast.LENGTH_LONG).show()}
     else Toast.makeText(ctx,"Long-press the home screen, tap Widgets, "+
      "then choose R2 Store Quick install.",Toast.LENGTH_LONG).show()
    }catch(e:Exception){
     Toast.makeText(ctx,"Long-press the home screen, tap Widgets, "+
      "then choose R2 Store Quick install.",Toast.LENGTH_LONG).show()}},
   modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,
    contentColor=OnInk),shape=RoundedCornerShape(18.dp)){
   Text("Add widget to home screen",fontWeight=FontWeight.SemiBold,
    fontSize=13.sp)}}}

// ---- 7. Per-app local note ----
@Composable fun AppNoteCard(a:StoreApp){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var saved by remember(a.id){mutableStateOf(
  prefs.getString("note_"+a.id,"")?:"")}
 var draft by remember(a.id){mutableStateOf(saved)}
 Column(Modifier.padding(horizontal=20.dp).padding(top=22.dp)
  .fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(20.dp)).padding(16.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.StickyNote2,"My note",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  My note",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
   Spacer(Modifier.width(8.dp));FreeBadge(a)}
  Text("A private note about "+a.name+", saved only on this phone. "+
   "It is included in your settings backup export.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=6.dp))
  if(saved.isNotBlank())
   Text(saved,color=Ink,fontSize=14.sp,
    modifier=Modifier.padding(top=10.dp))
  OutlinedTextField(value=draft,onValueChange={draft=it.take(1000)},
   placeholder={Text("Write a note about this app…",color=Dim)},
   modifier=Modifier.fillMaxWidth().padding(top=10.dp),
   minLines=2,maxLines=5,
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,
    unfocusedTextColor=Ink,focusedBorderColor=Accent,
    unfocusedBorderColor=LineStrong))
  Spacer(Modifier.height(10.dp))
  Row{
   Button(onClick={saved=draft.trim()
     if(saved.isBlank())prefs.edit().remove("note_"+a.id).apply()
     else prefs.edit().putString("note_"+a.id,saved).apply()
     Toast.makeText(ctx,if(saved.isBlank())"Note deleted"
      else "Note saved on this device",Toast.LENGTH_SHORT).show()},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,
     contentColor=OnInk),shape=RoundedCornerShape(18.dp)){
    Text("Save note",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   if(saved.isNotBlank()||draft.isNotBlank()){
    Spacer(Modifier.width(10.dp))
    OutlinedButton(onClick={saved="";draft=""
      prefs.edit().remove("note_"+a.id).apply()
      Toast.makeText(ctx,"Note deleted",Toast.LENGTH_SHORT).show()},
     shape=RoundedCornerShape(18.dp)){
     Text("Delete note",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}

// ---- 9. Developer page ----
@Composable fun DeveloperScreen(apps:List<StoreApp>,onBack:()->Unit,
 onOpen:(StoreApp)->Unit,installed:(StoreApp)->Int,
 downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,
 wishlist:Set<String>,onWish:(StoreApp)->Unit,
 localCounts:Map<String,Int>){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 val mine=apps.filter{it.dev=="Gyan"}.ifEmpty{apps}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=40.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Text("Developer",color=Ink,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
    Spacer(Modifier.weight(1f))
    IconButton(onClick={
     val text="Apps by Gyan on R2 Store:\n"+
      mine.joinToString("\n"){"• "+it.name+" "+it.versionName}+
      "\nGet R2 Store:\n"+STORE_LINK
     ctx.startActivity(Intent.createChooser(
      Intent(Intent.ACTION_SEND).setType("text/plain")
       .putExtra(Intent.EXTRA_TEXT,text),"Share developer page"))}){
     Icon(Icons.Filled.Share,"Share developer page",tint=Ink)}}
   Column(Modifier.padding(horizontal=20.dp)
    .clip(RoundedCornerShape(26.dp))
    .background(Brush.linearGradient(listOf(Color(0xFF0B1B24),Card)))
    .border(1.dp,Line,RoundedCornerShape(26.dp)).padding(22.dp)){
    Box(Modifier.size(72.dp).clip(CircleShape)
     .background(Brush.linearGradient(listOf(Accent,Color(0xFFBF5AF2)))),
     contentAlignment=Alignment.Center){
     Text("G",color=Color.White,fontSize=32.sp,fontWeight=FontWeight.Bold)}
    Row(Modifier.padding(top=14.dp),verticalAlignment=Alignment.CenterVertically){
     Text("Gyan",color=Ink,fontSize=26.sp,fontWeight=FontWeight.Bold)
     Spacer(Modifier.width(8.dp));VerifiedBadge()}
    Text("Independent Android developer. Every app in R2 Store is built "+
     "and published by Gyan and downloaded directly from his GitHub — "+
     "no ads, no paid apps, every app here is free.",
     color=Dim,fontSize=14.sp,modifier=Modifier.padding(top=8.dp))
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Apps","${mine.size}")
     Stat("Categories","${mine.map{it.cat}.distinct().size}")
     Stat("Price","Free")
     Stat("Store","R2 Store")}
    Spacer(Modifier.height(16.dp))
    Row{
     Button(onClick={val on=!favDevState.value;favDevState.value=on
       prefs.edit().putBoolean("favDev_Gyan",on).apply()
       Toast.makeText(ctx,if(on)"Following Gyan — his apps get a star "+
        "and a Home section" else "Unfollowed Gyan",
        Toast.LENGTH_SHORT).show()},
      modifier=Modifier.pressScale(),
      colors=ButtonDefaults.buttonColors(
       containerColor=if(favDevState.value)Card2 else Ink,
       contentColor=if(favDevState.value)Ink else OnInk),
      shape=RoundedCornerShape(18.dp)){
      Icon(if(favDevState.value)Icons.Filled.Star
       else Icons.Filled.StarBorder,"Follow developer",
       modifier=Modifier.size(16.dp))
      Text(if(favDevState.value)"  Following" else "  Follow",
       fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
     Spacer(Modifier.width(10.dp))
     OutlinedButton(onClick={
       ctx.startActivity(Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain")
         .putExtra(Intent.EXTRA_TEXT,
          "R2 Store — apps by Gyan, direct downloads:\n"+STORE_LINK),
        "Share R2 Store"))},shape=RoundedCornerShape(18.dp)){
      Icon(Icons.Filled.Share,"Share",tint=Ink,modifier=Modifier.size(16.dp))
      Text("  Share",color=Ink,fontSize=13.sp)}}}
   Text("All apps by Gyan",color=Ink,fontSize=20.sp,
    fontWeight=FontWeight.Bold,modifier=Modifier.padding(20.dp,20.dp,20.dp,4.dp))
   Text("Verified developer means these apps are published by the store "+
    "owner (Gyan) in this catalog.",color=Dim,fontSize=12.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))}
  items(mine){a->
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},
    {onAction(a)},a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}}

@Composable fun DeveloperEntryCard(onOpenDeveloper:()->Unit){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(48.dp).clip(CircleShape)
    .background(Brush.linearGradient(listOf(Accent,Color(0xFFBF5AF2)))),
    contentAlignment=Alignment.Center){
    Text("G",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)}
   Spacer(Modifier.width(14.dp))
   Column(Modifier.weight(1f)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Text("Gyan",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
     Spacer(Modifier.width(6.dp));VerifiedBadge(compact=true)}
    Text("Developer page — all apps by Gyan",color=Dim,fontSize=13.sp)}}
  Spacer(Modifier.height(12.dp))
  Button(onClick=onOpenDeveloper,modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,
    contentColor=OnInk),shape=RoundedCornerShape(18.dp)){
   Text("Open developer page",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}

// ---- 10. First-run tour (skippable, replayable from Profile) ----
@Composable fun TourOverlay(onDone:()->Unit){
 var step by remember{mutableStateOf(0)}
 val steps=listOf(
  Triple(Icons.Filled.Home,"Welcome to R2 Store",
   "This is Gyan's own app store. Every app here is free and downloads "+
   "directly from his GitHub. Use the capsule dock at the bottom to move "+
   "between For you, Apps, Search, Updates and You."),
  Triple(Icons.Filled.GridView,"Find and install apps",
   "Tap any app to open its page: big banner, screenshots you can tap "+
   "and swipe fullscreen, what's new, version history and your own "+
   "private note. Tap Install to download."),
  Triple(Icons.Filled.VerifiedUser,"Safety check first",
   "After a download, R2 Store checks the file size and SHA-256 and "+
   "shows the result before Android installs anything. Android will "+
   "ask once to allow installs from R2 Store."),
  Triple(Icons.Filled.Download,"Updates and health",
   "The Updates tab and the home-screen widgets show what needs "+
   "updating. In Profile you will find the app health check, download "+
   "calendar, settings backup and the developer page."),
  Triple(Icons.Filled.Favorite,"Make it yours",
   "Save apps to your Wishlist, pick an accent colour, follow Gyan as "+
   "your favourite developer, and replay this tour any time from "+
   "Profile. Ratings and reviews stay on this device until a backend "+
   "is configured — nothing is faked."))
 val (icon,title,body)=steps[step]
 Dialog(onDismissRequest=onDone,
  properties=DialogProperties(usePlatformDefaultWidth=false)){
  Box(Modifier.fillMaxSize().background(Color(0xCC000000))
   .padding(20.dp),contentAlignment=Alignment.Center){
   Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
    .background(Glass).border(1.dp,LineStrong,RoundedCornerShape(28.dp))
    .padding(24.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
      .background(Card2).border(1.dp,Line,RoundedCornerShape(16.dp)),
      contentAlignment=Alignment.Center){
      Icon(icon,title,tint=Accent,modifier=Modifier.size(26.dp))}
     Spacer(Modifier.weight(1f))
     Text("${step+1} / ${steps.size}",color=Dim,fontSize=12.sp,
      fontWeight=FontWeight.SemiBold)}
    Text(title,color=Ink,fontSize=22.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=16.dp))
    Text(body,color=Dim,fontSize=14.sp,modifier=Modifier.padding(top=8.dp))
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
     steps.indices.forEach{i->
      Box(Modifier.height(5.dp).weight(1f).clip(RoundedCornerShape(3.dp))
       .background(if(i<=step)Accent else Card2))}}
    Spacer(Modifier.height(18.dp))
    Row(verticalAlignment=Alignment.CenterVertically){
     TextButton(onClick=onDone){Text("Skip tour",color=Dim,fontSize=13.sp)}
     Spacer(Modifier.weight(1f))
     if(step>0){OutlinedButton(onClick={step--},
       shape=RoundedCornerShape(18.dp)){
       Text("Back",color=Ink,fontSize=13.sp)}
      Spacer(Modifier.width(10.dp))}
     Button(onClick={if(step<steps.size-1)step++ else onDone()},
      modifier=Modifier.pressScale(),
      colors=ButtonDefaults.buttonColors(containerColor=Ink,
       contentColor=OnInk),shape=RoundedCornerShape(18.dp)){
      Text(if(step<steps.size-1)"Next" else "Start using R2 Store",
       fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}}}}
