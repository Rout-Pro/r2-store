package com.gyan.r2store

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

const val CATALOG_URL="https://raw.githubusercontent.com/Rout-Pro/r2-store/main/catalog.json"
const val STORE_LINK="https://github.com/Rout-Pro/r2-store/releases/download/store/R2Store-arm64.apk"
const val STORE_VC=2

data class Hist(val version:String,val date:String,val notes:String)
data class StoreApp(val id:String,val name:String,val dev:String,val cat:String,val sub:String,
 val about:String,val whatsNew:String,val pkg:String,val versionName:String,val versionCode:Int,
 val sizeBytes:Long,val url:String,val archive:String,val sha:String?,val featured:Boolean,
 val banner:String,val shots:List<String>,val rating:Double?,val downloads:Long,val history:List<Hist>)

sealed interface Dl { object Idle:Dl
 data class Running(val pct:Int,val paused:Boolean=false,val speedBps:Long=0,val etaSec:Long=-1):Dl
 data class Done(val file:File):Dl; data class Failed(val msg:String):Dl }

val Bg=Color(0xFF000000); val Card=Color(0xFF101014); val Card2=Color(0xFF17171D)
val Ink=Color(0xFFF5F5F7); val Dim=Color(0xFF9A9AA3); val Accent=Color(0xFF0A84FF)
val Green=Color(0xFF30D158); val Glass=Color(0xE61A1A20)

fun parseCatalog(json:String):List<StoreApp>{
 val arr=JSONObject(json).getJSONArray("apps"); val out=mutableListOf<StoreApp>()
 for(i in 0 until arr.length()){val o=arr.getJSONObject(i)
  val shots=mutableListOf<String>(); val sa=o.optJSONArray("screenshots")
  if(sa!=null)for(j in 0 until sa.length())shots+=sa.optString(j)
  val hist=mutableListOf<Hist>(); val ha=o.optJSONArray("history")
  if(ha!=null)for(j in 0 until ha.length()){val h=ha.getJSONObject(j)
   hist+=Hist(h.optString("version"),h.optString("date"),h.optString("notes"))}
  out+=StoreApp(o.getString("id"),o.getString("name"),o.optString("dev","Gyan"),o.getString("cat"),
   o.getString("sub"),o.getString("about"),o.optString("whatsNew"),o.getString("package"),
   o.getString("versionName"),o.getInt("versionCode"),o.getLong("sizeBytes"),o.getString("downloadUrl"),
   o.optString("archive","apk"),o.optString("sha256").ifBlank{null},o.optBoolean("featured"),
   o.optString("bannerUrl"),shots,
   if(o.isNull("rating"))null else o.optDouble("rating").takeIf{it>0},
   o.optLong("downloads",0),hist)}
 return out}

fun iconFor(a:StoreApp):ImageVector=when(a.id){
 "iris"->Icons.Filled.AutoAwesome; "r2ble"->Icons.Filled.Bluetooth; "r2pro"->Icons.Filled.PlayCircle
 "agentx"->Icons.Filled.SmartToy; "rout"->Icons.Filled.Brush; "max"->Icons.Filled.Chat
 else->Icons.Filled.Apps}
fun colorsFor(a:StoreApp):List<Color> = when(a.id){
 "iris"->listOf(Color(0xFF123B4F),Color(0xFF0E7C86)); "r2ble"->listOf(Color(0xFF0A2A5E),Color(0xFF0A84FF))
 "r2pro"->listOf(Color(0xFF3B0A4F),Color(0xFFBF5AF2)); "agentx"->listOf(Color(0xFF0B3D2E),Color(0xFF30D158))
 "rout"->listOf(Color(0xFF4F2A0A),Color(0xFFFF9F0A)); else->listOf(Color(0xFF2C2C34),Color(0xFF636366))}
fun fmtSize(b:Long):String=when{ b>=1_000_000_000->"%.2f GB".format(b/1e9)
 b>=1_000_000->"%.1f MB".format(b/1e6); b>=1000->"%.0f KB".format(b/1000.0); else->"$b B"}
fun fmtSpeed(bps:Long):String=if(bps<=0)"—" else fmtSize(bps)+"/s"
fun fmtEta(sec:Long):String=when{ sec<0->"—"; sec<60->"${sec}s left"
 sec<3600->"${sec/60}m ${sec%60}s left"; else->"${sec/3600}h ${(sec%3600)/60}m left"}
fun ratingText(a:StoreApp):String=if(a.rating==null)"★ New" else "★ %.1f".format(a.rating)
fun downloadsText(a:StoreApp):String=if(a.downloads<=0)"New" else "${a.downloads} downloads"

fun fetchCatalog():Pair<List<StoreApp>,Int>{
 val c=URL(CATALOG_URL).openConnection() as HttpURLConnection
 c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","R2Store/1.1")
 if(c.responseCode!=200)throw Exception("Server ${c.responseCode}")
 val json=c.inputStream.bufferedReader().readText()
 return parseCatalog(json) to JSONObject(json).optInt("storeVersionCode",STORE_VC)}

fun installedVcOf(ctx:Context,pkg:String):Int=try{
 val pi=ctx.packageManager.getPackageInfo(pkg,0)
 if(Build.VERSION.SDK_INT>=28)pi.longVersionCode.toInt() else @Suppress("DEPRECATION")pi.versionCode
}catch(e:Exception){-1}

class UpdateWorker(ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
 override suspend fun doWork():Result=withContext(Dispatchers.IO){
  try{val (apps,storeVc)=fetchCatalog()
   val updates=apps.filter{val v=installedVcOf(applicationContext,it.pkg);v>=0&&it.versionCode>v}
   val storeNew=storeVc>STORE_VC
   if(updates.isNotEmpty()||storeNew){
    val nm=applicationContext.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("updates","App updates",NotificationManager.IMPORTANCE_DEFAULT))
    val intent=Intent(applicationContext,MainActivity::class.java).putExtra("tab",3)
     .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pi=PendingIntent.getActivity(applicationContext,7,intent,
     PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val text=when{storeNew&&updates.isNotEmpty()->"R2 Store update + ${updates.size} app update(s) available"
     storeNew->"A new R2 Store version is available"
     else->updates.joinToString(", "){it.name}+" update available"}
    nm.notify(42,NotificationCompat.Builder(applicationContext,"updates")
     .setSmallIcon(android.R.drawable.stat_sys_download_done)
     .setContentTitle("R2 Store").setContentText(text)
     .setStyle(NotificationCompat.BigTextStyle().bigText(text))
     .setContentIntent(pi).setAutoCancel(true).build())}
   Result.success()
  }catch(e:Exception){Result.retry()}}}

class MainActivity:ComponentActivity(){
 override fun onCreate(s:Bundle?){super.onCreate(s)
  val req=PeriodicWorkRequestBuilder<UpdateWorker>(12,TimeUnit.HOURS)
   .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
  WorkManager.getInstance(this).enqueueUniquePeriodicWork("r2store-updates",
   ExistingPeriodicWorkPolicy.KEEP,req)
  val startTab=intent?.getIntExtra("tab",0)?:0
  setContent{MaterialTheme(colorScheme=darkColorScheme(background=Bg,surface=Card,onBackground=Ink,onSurface=Ink)){
   StoreRoot(startTab)}}}}

// ---- remote image with memory+disk cache + shimmer placeholder ----
val imgCache=mutableMapOf<String,Bitmap>()
@Composable fun RemoteImage(url:String,modifier:Modifier,contentScale:ContentScale=ContentScale.Crop){
 val ctx=LocalContext.current
 var bmp by remember(url){mutableStateOf(imgCache[url])}
 LaunchedEffect(url){if(bmp==null&&url.isNotBlank())withContext(Dispatchers.IO){
  try{val f=File(File(ctx.cacheDir,"imgs").apply{mkdirs()},
    MessageDigest.getInstance("MD5").digest(url.toByteArray()).joinToString(""){"%02x".format(it)}+".img")
   val bytes=if(f.exists()&&f.length()>0)f.readBytes() else{
    val c=URL(url).openConnection() as HttpURLConnection;c.connectTimeout=8000;c.readTimeout=12000
    if(c.responseCode!=200)throw Exception("img ${c.responseCode}")
    c.inputStream.readBytes().also{f.writeBytes(it)}}
   BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.let{b->
    imgCache[url]=b;withContext(Dispatchers.Main){bmp=b}}
  }catch(e:Exception){}}}
 if(bmp!=null)Image(bmp!!.asImageBitmap(),null,modifier,contentScale=contentScale)
 else{val t=rememberInfiniteTransition(label="sh")
  val x by t.animateFloat(0f,1f,infiniteRepeatable(tween(1100),RepeatMode.Reverse),label="shx")
  Box(modifier.background(Brush.linearGradient(
   listOf(Card,Card2.copy(alpha=0.55f+0.45f*x),Card))))}}

@Composable fun Modifier.pressScale():Modifier{
 val src=remember{MutableInteractionSource()}
 val pressed by src.collectIsPressedAsState()
 val s by animateFloatAsState(if(pressed)0.96f else 1f,tween(120),label="press")
 return this.scale(s)}

@Composable fun EnterAnim(index:Int,content:@Composable ()->Unit){
 var shown by remember{mutableStateOf(false)}
 LaunchedEffect(Unit){delay((index.coerceAtMost(10)*55).toLong());shown=true}
 val a by animateFloatAsState(if(shown)1f else 0f,tween(380),label="enter")
 Box(Modifier.alpha(a).offset(y=((1f-a)*18).dp)){content()}}

@Composable fun StoreRoot(startTab:Int=0){
 val ctx=LocalContext.current; val scope=rememberCoroutineScope()
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var apps by remember{mutableStateOf<List<StoreApp>>(emptyList())}
 var tab by remember{mutableStateOf(startTab)}; var detail by remember{mutableStateOf<StoreApp?>(null)}
 var query by remember{mutableStateOf("")}; var cat by remember{mutableStateOf("All")}
 var refresh by remember{mutableStateOf(0)}
 var lastChecked by remember{mutableStateOf(prefs.getLong("lastChecked",0L))}
 var checking by remember{mutableStateOf(false)}
 var recents by remember{mutableStateOf(
  prefs.getString("recents","")!!.split("\n").filter{it.isNotBlank()})}
 val downloads=remember{mutableStateMapOf<String,Dl>()}
 val jobs=remember{mutableMapOf<String,Job>()}
 val paused=remember{mutableStateMapOf<String,Boolean>()}

 val notifLauncher=rememberLauncherForActivityResult(
  ActivityResultContracts.RequestPermission()){}
 LaunchedEffect(Unit){
  if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(ctx,
    Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
   notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)}

 fun installedVc(pkg:String):Int{refresh;return installedVcOf(ctx,pkg)}

 fun checkUpdates(manual:Boolean){
  if(checking)return; checking=true
  scope.launch(Dispatchers.IO){try{
   val (parsed,_)=fetchCatalog()
   withContext(Dispatchers.Main){if(parsed.isNotEmpty())apps=parsed
    lastChecked=System.currentTimeMillis()
    prefs.edit().putLong("lastChecked",lastChecked).apply(); refresh++
    if(manual)Toast.makeText(ctx,"Catalog updated",Toast.LENGTH_SHORT).show()}
  }catch(e:Exception){withContext(Dispatchers.Main){
    if(manual)Toast.makeText(ctx,"Check failed: ${e.message}",Toast.LENGTH_LONG).show()}}
  finally{withContext(Dispatchers.Main){checking=false}}}}}

 LaunchedEffect(Unit){
  apps=parseCatalog(ctx.assets.open("catalog.json").bufferedReader().readText())
  checkUpdates(false)}
 LaunchedEffect(tab,detail){refresh++}

 fun install(file:File){
  if(Build.VERSION.SDK_INT>=26&&!ctx.packageManager.canRequestPackageInstalls()){
   Toast.makeText(ctx,"Allow R2 Store to install apps, then tap Install again",Toast.LENGTH_LONG).show()
   ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+ctx.packageName)))
   return}
  val uri=FileProvider.getUriForFile(ctx,"com.gyan.r2store.files",file)
  ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))}

 fun startDownload(a:StoreApp){
  if(jobs[a.id]?.isActive==true)return
  paused[a.id]=false
  jobs[a.id]=scope.launch(Dispatchers.IO){
   try{
    val dir=File(ctx.filesDir,"downloads").apply{mkdirs()}
    val part=File(dir,a.id+".part"); part.delete()
    var conn=URL(a.url).openConnection() as HttpURLConnection
    conn.instanceFollowRedirects=true;conn.connectTimeout=15000;conn.readTimeout=30000
    conn.setRequestProperty("User-Agent","R2Store/1.1")
    var code=conn.responseCode; var hops=0
    while(code in 300..399&&hops<6){val loc=conn.getHeaderField("Location")?:break;conn.disconnect()
     conn=URL(loc).openConnection() as HttpURLConnection;conn.instanceFollowRedirects=true
     conn.setRequestProperty("User-Agent","R2Store/1.1");code=conn.responseCode;hops++}
    if(code!=200)throw Exception("Server returned $code")
    val total=if(conn.contentLengthLong>0)conn.contentLengthLong else a.sizeBytes
    var done=0L; val buf=ByteArray(64*1024)
    var lastT=System.currentTimeMillis(); var lastBytes=0L; var speed=0.0
    conn.inputStream.use{input->part.outputStream().use{out->
     while(true){
      while(paused[a.id]==true){withContext(Dispatchers.Main){
        downloads[a.id]=Dl.Running((done*100/total).toInt(),true,0,-1)};delay(300)
       lastT=System.currentTimeMillis();lastBytes=done}
      if(!isActive){part.delete();withContext(Dispatchers.Main){downloads[a.id]=Dl.Idle};return@launch}
      val n=input.read(buf);if(n<0)break;out.write(buf,0,n);done+=n
      val now=System.currentTimeMillis()
      if(now-lastT>=400){val inst=(done-lastBytes)*1000.0/(now-lastT)
       speed=if(speed==0.0)inst else speed*0.7+inst*0.3;lastT=now;lastBytes=done}
      val pct=(done*100/total).toInt().coerceIn(0,100)
      val eta=if(speed>0)((total-done)/speed).toLong() else -1
      withContext(Dispatchers.Main){downloads[a.id]=Dl.Running(pct,false,speed.toLong(),eta)}}}}
    if(a.sizeBytes>0&&done!=a.sizeBytes)throw Exception("Size mismatch: got $done, expected ${a.sizeBytes}")
    if(a.sha!=null){val md=MessageDigest.getInstance("SHA-256")
     part.inputStream().use{val b=ByteArray(64*1024);while(true){val n=it.read(b);if(n<0)break;md.update(b,0,n)}}
     val hex=md.digest().joinToString(""){"%02x".format(it)}
     if(hex!=a.sha){part.delete();throw Exception("File check failed (SHA-256). Download again.")}}
    val apk=File(dir,a.id+".apk")
    if(a.archive=="zip"){var found=false
     ZipInputStream(part.inputStream()).use{z->var e=z.nextEntry
      while(e!=null){if(e.name.endsWith(".apk",true)){apk.outputStream().use{z.copyTo(it)};found=true;break};e=z.nextEntry}}
     part.delete();if(!found)throw Exception("No APK inside the downloaded zip")
    }else{apk.delete();part.renameTo(apk)}
    withContext(Dispatchers.Main){downloads[a.id]=Dl.Done(apk);install(apk)}
   }catch(e:CancellationException){withContext(Dispatchers.Main){downloads[a.id]=Dl.Idle}}
   catch(e:Exception){withContext(Dispatchers.Main){downloads[a.id]=Dl.Failed(e.message?:"Download failed")}}
  }}

 fun act(a:StoreApp){actionFor(a,installedVc(a.pkg),downloads[a.id]?:Dl.Idle,ctx,
   {startDownload(a)},{paused[a.id]=!(paused[a.id]?:false)},{jobs[a.id]?.cancel()},
   {(downloads[a.id] as? Dl.Done)?.let{install(it.file)}})}

 fun shareApp(a:StoreApp){
  val text="Get ${a.name} ${a.versionName} on R2 Store (apps by Gyan):\n$STORE_LINK"
  ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND)
   .setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Share ${a.name}"))}
 fun shareStore(){
  ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
   .putExtra(Intent.EXTRA_TEXT,"R2 Store — apps by Gyan, direct downloads:\n$STORE_LINK"),"Share R2 Store"))}

 fun saveRecent(q:String){val t=q.trim();if(t.isBlank())return
  recents=(listOf(t)+recents.filter{!it.equals(t,true)}).take(8)
  prefs.edit().putString("recents",recents.joinToString("\n")).apply()}

 val updates=apps.filter{val v=installedVc(it.pkg);v>=0&&it.versionCode>v}
 Box(Modifier.fillMaxSize().background(Bg)){
  AnimatedContent(targetState=detail?.id?:("tab"+tab),
   transitionSpec={slideInHorizontally(tween(320)){it/6}+fadeIn(tween(320)) togetherWith
    slideOutHorizontally(tween(320)){-it/6}+fadeOut(tween(220))},label="screen"){key->
   Box(Modifier.fillMaxSize()){
   if(detail!=null){val d=detail!!
    DetailScreen(d,installedVc(d.pkg),downloads[d.id]?:Dl.Idle,{detail=null},{act(d)},{shareApp(d)})
   }else{
    when(tab){
     0->HomeScreen(apps,cat,{cat=it},{detail=it},{installedVc(it.pkg)},downloads,{act(it)},{tab=1})
     1->SearchScreen(apps,query,{query=it},{saveRecent(it.name);detail=it},recents,
        {query=it},{recents=emptyList();prefs.edit().remove("recents").apply()},
        {installedVc(it.pkg)},downloads,{act(it)})
     2->AppsScreen(apps,cat,{cat=it},{detail=it},{installedVc(it.pkg)},downloads,{act(it)},ctx)
     3->UpdatesScreen(updates,{detail=it},{startDownload(it)},downloads,checking,lastChecked){checkUpdates(true)}
     else->ProfileScreen(apps.size,updates.size,checking,lastChecked,{checkUpdates(true)},{shareStore()})
    }}}}
  if(detail==null)Dock(tab,updates.size){tab=it}
 }}

fun actionFor(a:StoreApp,installed:Int,dl:Dl,ctx:Context,download:()->Unit,pause:()->Unit,cancel:()->Unit,installAgain:()->Unit){
 when(dl){is Dl.Running->pause();is Dl.Done->installAgain()
  else->if(installed>=a.versionCode){
    val i=ctx.packageManager.getLaunchIntentForPackage(a.pkg)
    if(i!=null)ctx.startActivity(i) else Toast.makeText(ctx,"App has no launcher screen",Toast.LENGTH_SHORT).show()
   }else download()}}

@Composable fun Dock(tab:Int,badge:Int,onTab:(Int)->Unit){
 val items=listOf(Triple("Home",Icons.Filled.Home,0),Triple("Search",Icons.Filled.Search,1),
  Triple("Apps",Icons.Filled.GridView,2),Triple("Updates",Icons.Filled.Download,3),
  Triple("Profile",Icons.Filled.Person,4))
 Box(Modifier.fillMaxSize().padding(14.dp),contentAlignment=Alignment.BottomCenter){
  Row(Modifier.clip(RoundedCornerShape(32.dp)).background(Glass)
   .border(1.dp,Color(0x33FFFFFF),RoundedCornerShape(32.dp)).padding(6.dp),
   verticalAlignment=Alignment.CenterVertically){
   items.forEach{(label,icon,idx)->val sel=tab==idx
    val bg by animateColorAsState(if(sel)Ink else Color.Transparent,tween(300),label="dock")
    Row(Modifier.clip(RoundedCornerShape(26.dp)).background(bg).pressScale()
     .clickable{onTab(idx)}.padding(horizontal=if(sel)16.dp else 12.dp,vertical=10.dp),
     verticalAlignment=Alignment.CenterVertically){
     Box{Icon(icon,label,tint=if(sel)Color.Black else Dim,modifier=Modifier.size(22.dp))
      if(idx==3&&badge>0)Box(Modifier.align(Alignment.TopEnd).offset(6.dp,(-4).dp).size(16.dp)
       .clip(CircleShape).background(Green),contentAlignment=Alignment.Center){
       Text("$badge",color=Color.Black,fontSize=10.sp,fontWeight=FontWeight.Bold)}}
     AnimatedVisibility(sel){Text("  $label",color=Color.Black,fontWeight=FontWeight.SemiBold,fontSize=14.sp)}
    }}}}}

@Composable fun Header(){
 Row(Modifier.fillMaxWidth().padding(20.dp,18.dp,20.dp,6.dp),verticalAlignment=Alignment.CenterVertically){
  Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Card2)
   .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){
   Text("R2",fontWeight=FontWeight.Bold,fontSize=17.sp,color=Ink)}
  Spacer(Modifier.width(12.dp))
  Column{Text("R2 Store",fontSize=22.sp,fontWeight=FontWeight.Bold,color=Ink)
   Text("Apps by Gyan",color=Dim,fontSize=13.sp)}
  Spacer(Modifier.weight(1f))
  Box(Modifier.size(40.dp).clip(CircleShape).background(Card2),contentAlignment=Alignment.Center){
   Text("G",color=Ink,fontWeight=FontWeight.SemiBold)}}}

@Composable fun SearchPill(query:String,onQuery:(String)->Unit,enabled:Boolean=true,onClick:()->Unit={}){
 Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp).clip(RoundedCornerShape(26.dp))
  .background(Card).border(1.dp,Color(0x1AFFFFFF),RoundedCornerShape(26.dp))
  .clickable(enabled=!enabled){onClick()}.padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.Search,"Search",tint=Dim,modifier=Modifier.size(20.dp))
  if(enabled)TextField(value=query,onValueChange=onQuery,placeholder={Text("Search apps",color=Dim)},
   colors=TextFieldDefaults.colors(focusedContainerColor=Color.Transparent,unfocusedContainerColor=Color.Transparent,
    focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent,
    focusedTextColor=Ink,unfocusedTextColor=Ink),singleLine=true,modifier=Modifier.weight(1f))
  else Text("  Search apps",color=Dim,modifier=Modifier.padding(vertical=16.dp))}}

@Composable fun Segmented(options:List<String>,sel:String,onSel:(String)->Unit){
 Row(Modifier.padding(horizontal=20.dp,vertical=8.dp).clip(RoundedCornerShape(24.dp)).background(Glass)
  .border(1.dp,Color(0x2AFFFFFF),RoundedCornerShape(24.dp)).padding(4.dp)
  .horizontalScroll(rememberScrollState())){
  options.forEach{c->val s=sel==c
   val bg by animateColorAsState(if(s)Ink else Color.Transparent,tween(350),label="seg")
   Box(Modifier.clip(RoundedCornerShape(20.dp)).background(bg).clickable{onSel(c)}
    .padding(horizontal=16.dp,vertical=8.dp)){
    Text(c,color=if(s)Color.Black else Dim,fontSize=14.sp,
     fontWeight=if(s)FontWeight.SemiBold else FontWeight.Normal)}}}}

@Composable fun CategorySwitch(cat:String,onCat:(String)->Unit)=
 Segmented(listOf("All","AI","Tools","Entertainment","Create"),cat,onCat)

@Composable fun AppIcon(a:StoreApp,size:Int=56){
 Box(Modifier.size(size.dp).clip(RoundedCornerShape((size/4).dp))
  .background(Brush.linearGradient(colorsFor(a))),contentAlignment=Alignment.Center){
  Icon(iconFor(a),a.name,tint=Color.White,modifier=Modifier.size((size/2).dp))}}

@Composable fun ActionButton(a:StoreApp,installed:Int,dl:Dl,onAction:()->Unit){
 val label=when(dl){is Dl.Running->if(dl.paused)"Resume ${dl.pct}%" else "${dl.pct}%  ❚❚"
  is Dl.Done->"Install";is Dl.Failed->"Retry"
  else->when{installed<0->"Install";installed<a.versionCode->"Update";else->"Open"}}
 Column(horizontalAlignment=Alignment.CenterHorizontally){
  Button(onClick=onAction,modifier=Modifier.pressScale(),colors=ButtonDefaults.buttonColors(
   containerColor=if(label=="Open")Card2 else Ink,contentColor=if(label=="Open")Ink else Color.Black),
   shape=RoundedCornerShape(20.dp),contentPadding=PaddingValues(horizontal=18.dp,vertical=8.dp)){
   Text(label,fontWeight=FontWeight.SemiBold,fontSize=14.sp)}
  if(dl is Dl.Running){LinearProgressIndicator(progress={dl.pct/100f},color=Accent,
   trackColor=Card2,modifier=Modifier.width(110.dp).padding(top=6.dp).clip(RoundedCornerShape(3.dp)))
   Text(if(dl.paused)"Paused" else "${fmtSpeed(dl.speedBps)} • ${fmtEta(dl.etaSec)}",
    color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=4.dp))}
  if(dl is Dl.Failed)Text(dl.msg,color=Color(0xFFFF453A),fontSize=11.sp,
   modifier=Modifier.width(110.dp).padding(top=4.dp))}}

@Composable fun AppCard(a:StoreApp,installed:Int,dl:Dl,onOpen:()->Unit,onAction:()->Unit){
 Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=5.dp).clip(RoundedCornerShape(22.dp))
  .background(Card).border(1.dp,Color(0x14FFFFFF),RoundedCornerShape(22.dp)).pressScale()
  .clickable{onOpen()}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
  AppIcon(a);Spacer(Modifier.width(14.dp))
  Column(Modifier.weight(1f)){Text(a.name,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
   Text(a.sub,color=Dim,fontSize=13.sp)
   Text("${ratingText(a)}  •  ${downloadsText(a)}  •  ${fmtSize(a.sizeBytes)}",color=Dim,fontSize=12.sp)}
  ActionButton(a,installed,dl,onAction)}}

@Composable fun HomeScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,onSearch:()->Unit){
 val featured=apps.firstOrNull{it.featured}?:apps.firstOrNull()
 val list=apps.filter{cat=="All"||it.cat==cat}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();SearchPill("",{},enabled=false,onClick=onSearch)}
  if(featured!=null)item{EnterAnim(0){
   Column{Text("Featured",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,10.dp,20.dp,8.dp))
   Column(Modifier.padding(horizontal=20.dp).clip(RoundedCornerShape(26.dp))
    .background(Brush.linearGradient(listOf(Color(0xFF0B1B24),Color(0xFF101014))))
    .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(26.dp))){
    if(featured.banner.isNotBlank())
     RemoteImage(featured.banner,Modifier.fillMaxWidth().height(170.dp))
    Column(Modifier.padding(20.dp)){
    Text("FEATURED APP",color=Accent,fontSize=12.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(8.dp));AppIcon(featured,64)
    Text(featured.name,color=Ink,fontSize=30.sp,fontWeight=FontWeight.Bold)
    Text(featured.about,color=Dim,fontSize=14.sp)
    Text("${ratingText(featured)}  •  ${downloadsText(featured)}  •  ${featured.versionName}  •  ${fmtSize(featured.sizeBytes)}",
     color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=10.dp))
    Row{ActionButton(featured,installed(featured),downloads[featured.id]?:Dl.Idle){onAction(featured)}
     Spacer(Modifier.width(10.dp))
     OutlinedButton(onClick={onOpen(featured)},shape=RoundedCornerShape(20.dp)){Text("Details",color=Ink)}}}}}}}
  item{CategorySwitch(cat,onCat)
   Text(if(cat=="All")"All apps" else cat,color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,8.dp,20.dp,4.dp))}
  itemsIndexed(list){i,a->EnterAnim(i+1){
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)})}}
  if(list.isEmpty())item{Text("No apps in this category yet.",color=Dim,modifier=Modifier.padding(20.dp))}}}

@Composable fun Chip(text:String,onClick:()->Unit){
 Box(Modifier.clip(RoundedCornerShape(18.dp)).background(Card2)
  .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(18.dp)).pressScale()
  .clickable{onClick()}.padding(horizontal=14.dp,vertical=8.dp)){
  Text(text,color=Ink,fontSize=13.sp)}}

@Composable fun SearchScreen(apps:List<StoreApp>,query:String,onQuery:(String)->Unit,onOpen:(StoreApp)->Unit,
 recents:List<String>,onPick:(String)->Unit,onClearRecents:()->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit){
 val list=apps.filter{query.isBlank()||(it.name+" "+it.sub+" "+it.cat).contains(query,true)}
 val suggestions=if(query.isBlank())emptyList() else
  (apps.map{it.name}+apps.map{it.cat}.distinct())
   .filter{it.contains(query,true)&&!it.equals(query,true)}.distinct().take(6)
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();SearchPill(query,onQuery)}
  if(query.isBlank()&&recents.isNotEmpty())item{
   Row(Modifier.padding(20.dp,6.dp,20.dp,2.dp),verticalAlignment=Alignment.CenterVertically){
    Text("Recent searches",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    Spacer(Modifier.weight(1f))
    Text("Clear",color=Accent,fontSize=13.sp,modifier=Modifier.clickable{onClearRecents()})}
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp,vertical=6.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(recents){r->Chip(r){onPick(r)}}}}
  if(suggestions.isNotEmpty())item{
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp,vertical=6.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(suggestions){s->Chip(s){onPick(s)}}}}
  itemsIndexed(list){i,a->EnterAnim(i){
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)})}}
  if(list.isEmpty())item{Text("No app found for \"$query\".",color=Dim,modifier=Modifier.padding(20.dp))}}}

@Composable fun AppsScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,ctx:Context){
 var mode by remember{mutableStateOf("All Apps")}
 val mine=apps.filter{installed(it)>=0}
 val list=if(mode=="My Apps")mine else apps.filter{cat=="All"||it.cat==cat}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();Segmented(listOf("All Apps","My Apps"),mode){mode=it}
   if(mode=="All Apps")CategorySwitch(cat,onCat)
   else Text("${mine.size} installed from R2 Store",color=Dim,fontSize=13.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))}
  itemsIndexed(list){i,a->EnterAnim(i){Column{
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)})
   if(mode=="My Apps"){
    val size=try{File(ctx.packageManager.getApplicationInfo(a.pkg,0).sourceDir).length()}catch(e:Exception){0L}
    Row(Modifier.padding(horizontal=24.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
     Text("Installed ${a.versionName}  •  App size ${fmtSize(size)}",color=Dim,fontSize=12.sp)
     Spacer(Modifier.weight(1f))
     TextButton(onClick={ctx.startActivity(Intent(Intent.ACTION_DELETE,
       Uri.parse("package:"+a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}){
      Text("Uninstall",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}}
  if(list.isEmpty())item{Text(
   if(mode=="My Apps")"No R2 Store apps installed yet." else "No apps in this category yet.",
   color=Dim,modifier=Modifier.padding(20.dp))}}}

fun lastCheckedText(t:Long):String=if(t<=0)"Never checked yet" else
 "Last checked "+SimpleDateFormat("d MMM, h:mm a",Locale.ENGLISH).format(Date(t))

@Composable fun CheckRow(checking:Boolean,lastChecked:Long,onCheck:()->Unit){
 Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=8.dp).clip(RoundedCornerShape(20.dp))
  .background(Card).padding(16.dp),verticalAlignment=Alignment.CenterVertically){
  Column(Modifier.weight(1f)){
   Text("Update check",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
   Text(lastCheckedText(lastChecked)+"  •  auto-checks every 12 hours",color=Dim,fontSize=12.sp)}
  Button(onClick=onCheck,enabled=!checking,modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
   shape=RoundedCornerShape(18.dp)){
   Text(if(checking)"Checking…" else "Check now",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}

@Composable fun UpdatesScreen(updates:List<StoreApp>,onOpen:(StoreApp)->Unit,
 onUpdate:(StoreApp)->Unit,downloads:Map<String,Dl>,
 checking:Boolean,lastChecked:Long,onCheck:()->Unit){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();Text("Updates",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
   modifier=Modifier.padding(20.dp,10.dp,20.dp,4.dp));CheckRow(checking,lastChecked,onCheck)}
  if(updates.isEmpty())item{Column(Modifier.padding(20.dp)){
   Icon(Icons.Filled.CheckCircle,"ok",tint=Green,modifier=Modifier.size(40.dp))
   Text("All apps are up to date.",color=Dim,modifier=Modifier.padding(top=10.dp))}}
  itemsIndexed(updates){i,a->EnterAnim(i){
   AppCard(a,0,downloads[a.id]?:Dl.Idle,{onOpen(a)},{onUpdate(a)})}}}}

@Composable fun ProfileScreen(total:Int,updates:Int,checking:Boolean,lastChecked:Long,
 onCheck:()->Unit,onShareStore:()->Unit){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header()
  Column(Modifier.padding(20.dp).clip(RoundedCornerShape(24.dp)).background(Card).padding(20.dp)){
   Box(Modifier.size(64.dp).clip(CircleShape)
    .background(Brush.linearGradient(listOf(Accent,Color(0xFFBF5AF2)))),
    contentAlignment=Alignment.Center){
    Text("G",color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Bold)}
   Text("Gyan",color=Ink,fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
   Text("Developer  •  $total apps published  •  $updates update(s) available",color=Dim,fontSize=14.sp)
   Spacer(Modifier.height(14.dp))
   Text("R2 Store downloads apps directly from Gyan's GitHub. Android will ask once to allow installs from R2 Store.",
    color=Dim,fontSize=13.sp)
   Spacer(Modifier.height(14.dp))
   OutlinedButton(onClick=onShareStore,shape=RoundedCornerShape(20.dp)){
    Icon(Icons.Filled.Share,"Share",tint=Ink,modifier=Modifier.size(18.dp))
    Text("  Share R2 Store",color=Ink)}}}
  item{CheckRow(checking,lastChecked,onCheck)
   Text("R2 Store v1.1.0",color=Dim,fontSize=12.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=6.dp))}}}

@Composable fun DetailScreen(a:StoreApp,installed:Int,dl:Dl,onBack:()->Unit,onAction:()->Unit,onShare:()->Unit){
 var fullShot by remember{mutableStateOf<String?>(null)}
 if(fullShot!=null)Dialog(onDismissRequest={fullShot=null}){
  Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card)
   .clickable{fullShot=null}){
   RemoteImage(fullShot!!,Modifier.fillMaxWidth().height(560.dp),ContentScale.Fit)}}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=40.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Text(a.name,color=Ink,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
    Spacer(Modifier.weight(1f))
    IconButton(onClick=onShare){Icon(Icons.Filled.Share,"Share",tint=Ink)}}
   if(a.banner.isNotBlank())
    RemoteImage(a.banner,Modifier.fillMaxWidth().padding(horizontal=20.dp).height(180.dp)
     .clip(RoundedCornerShape(24.dp)))
   Column(Modifier.padding(horizontal=20.dp)){
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment=Alignment.CenterVertically){AppIcon(a,76);Spacer(Modifier.width(16.dp))
     Column{Text(a.name,color=Ink,fontSize=26.sp,fontWeight=FontWeight.Bold)
      Text(a.sub,color=Dim);Text("by ${a.dev}",color=Accent,fontSize=13.sp)}}
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp),
     horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Rating",ratingText(a));Stat("Downloads",downloadsText(a))
     Stat("Size",fmtSize(a.sizeBytes));Stat("Version",a.versionName)}
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp),
     horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Category",a.cat)
     Stat("Status",when{installed<0->"Not installed";installed<a.versionCode->"Update available";else->"Installed"})}
    Spacer(Modifier.height(18.dp))
    Row(verticalAlignment=Alignment.CenterVertically){
     ActionButton(a,installed,dl,onAction);Spacer(Modifier.width(10.dp))
     OutlinedButton(onClick=onShare,shape=RoundedCornerShape(20.dp)){
      Icon(Icons.Filled.Share,"Share",tint=Ink,modifier=Modifier.size(18.dp))
      Text("  Share",color=Ink)}}}}
  if(a.shots.isNotEmpty())item{
   Text("Screenshots",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,22.dp,20.dp,8.dp))
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp),
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    items(a.shots){s->RemoteImage(s,Modifier.width(150.dp).height(280.dp)
     .clip(RoundedCornerShape(20.dp)).pressScale().clickable{fullShot=s})}}}
  item{Column(Modifier.padding(horizontal=20.dp)){
    Text("About",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=22.dp,bottom=6.dp))
    Text(a.about,color=Dim,fontSize=15.sp)
    Text("What's new",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=20.dp,bottom=6.dp))
    Text(a.whatsNew,color=Dim,fontSize=15.sp)
    if(a.history.isNotEmpty()){
     Text("Version history",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
      modifier=Modifier.padding(top=20.dp,bottom=8.dp))
     a.history.forEach{h->
      Column(Modifier.fillMaxWidth().padding(vertical=4.dp).clip(RoundedCornerShape(18.dp))
       .background(Card).padding(14.dp)){
       Row{Text(h.version,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
        Spacer(Modifier.weight(1f));Text(h.date,color=Dim,fontSize=12.sp)}
       Text(h.notes,color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))}}}
    Text("Package: ${a.pkg}",color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=20.dp))}}}}

@Composable fun Stat(label:String,value:String){Column(horizontalAlignment=Alignment.CenterHorizontally){
 Text(value,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
 Text(label,color=Dim,fontSize=11.sp)}}
