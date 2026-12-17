package com.gyan.r2store

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.*
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

const val CATALOG_URL="https://raw.githubusercontent.com/Rout-Pro/r2-store/main/catalog.json"
const val STORE_LINK="https://github.com/Rout-Pro/r2-store/releases/download/store/R2Store-arm64.apk"
const val STORE_VC=5
const val STORE_VN="1.4.0"

data class Hist(val version:String,val date:String,val notes:String)
data class StoreApp(val id:String,val name:String,val dev:String,val cat:String,val sub:String,
 val about:String,val whatsNew:String,val pkg:String,val versionName:String,val versionCode:Int,
 val sizeBytes:Long,val url:String,val archive:String,val sha:String?,val featured:Boolean,
 val banner:String,val shots:List<String>,val rating:Double?,val downloads:Long,val history:List<Hist>,
 val devVerified:Boolean=false,val videoUrl:String="",val shotsNote:String="")

sealed interface Dl { object Idle:Dl; data class Queued(val pos:Int):Dl
 data class Running(val pct:Int,val paused:Boolean=false,val speedBps:Long=0,val etaSec:Long=-1):Dl
 data class Done(val file:File):Dl; data class Failed(val msg:String):Dl }

val Bg=Color(0xFF000000); val Card=Color(0xFF101014); val Card2=Color(0xFF17171D)
val Ink=Color(0xFFF5F5F7); val Dim=Color(0xFF9A9AA3)
val accentState=mutableStateOf(Color(0xFF0A84FF))
val Accent:Color get()=accentState.value
val ACCENTS=listOf("Blue" to Color(0xFF0A84FF),"Purple" to Color(0xFFBF5AF2),
 "Green" to Color(0xFF30D158),"Orange" to Color(0xFFFF9F0A),
 "Pink" to Color(0xFFFF375F),"Teal" to Color(0xFF64D2FF))
val Green=Color(0xFF30D158); val Glass=Color(0xE61A1A20)
val profileNameState=mutableStateOf("Gyan")
val profileColorState=mutableStateOf("Blue")
fun profileColor():Color=ACCENTS.firstOrNull{it.first==profileColorState.value}?.second?:Accent
fun profileInitial():String=profileNameState.value.trim().firstOrNull()?.uppercase()?: "G"

data class BackendCfg(val enabled:Boolean=false,val baseUrl:String="",val note:String="")
var backendCfg=BackendCfg()
// Supabase config is entered IN APP ONLY (Profile), stored in local prefs on this
// phone. It is never in the repo, catalog, APK or chat. Only the publishable
// anon key belongs here; the service_role key must never be pasted.
var supabaseUrl=""; var supabaseAnonKey=""
fun supabaseReady():Boolean=supabaseUrl.startsWith("https://")&&supabaseAnonKey.isNotBlank()
fun catalogBackendReady():Boolean=backendCfg.enabled&&backendCfg.baseUrl.startsWith("https://")
fun backendReady():Boolean=supabaseReady()||catalogBackendReady()
fun backendStatusText():String=when{
 supabaseReady()->"Supabase backend: configured in this app (${supabaseUrl}). Ratings, reviews and download counts sync to your Supabase project with the publishable anon key saved on this phone."
 catalogBackendReady()->"Reviews/downloads backend: connected (${backendCfg.baseUrl}). Ratings and download counts sync to the server."
 else->"Reviews/downloads backend: NOT CONFIGURED. Set up Supabase in Profile (step-by-step guide there) or ratings, reviews and download counts stay on this device only. Nothing is faked or sent anywhere."}
fun supabaseReq(method:String,path:String,body:JSONObject?):Pair<Int,String>{
 val c=URL(supabaseUrl.trimEnd('/')+"/rest/v1"+path).openConnection() as HttpURLConnection
 c.requestMethod=method;c.connectTimeout=8000;c.readTimeout=8000
 c.setRequestProperty("apikey",supabaseAnonKey)
 c.setRequestProperty("Authorization","Bearer "+supabaseAnonKey)
 c.setRequestProperty("Content-Type","application/json")
 c.setRequestProperty("User-Agent","R2Store/1.4")
 if(body!=null){c.doOutput=true;c.outputStream.use{it.write(body.toString().toByteArray())}}
 val code=c.responseCode
 val text=try{(if(code in 200..299)c.inputStream else c.errorStream)?.bufferedReader()?.readText()?:""}catch(e:Exception){""}
 return code to text}
fun supabaseTest():String{
 if(!supabaseReady())return "NOT CONFIGURED: enter your Supabase project URL and publishable anon key first."
 return try{val (code,text)=supabaseReq("GET","/ratings?select=app_id&limit=1",null)
  when(code){200->"Connected. Supabase answered and the ratings table is readable with the anon key."
   401,403->"Supabase rejected the key (HTTP $code). Check the publishable anon key and the RLS policies from the guide."
   404->"Connected to Supabase, but the ratings table was not found (HTTP 404). Run the tables SQL from the guide."
   else->"Supabase answered HTTP $code. "+text.take(160)}}
 catch(e:Exception){"Could not reach Supabase: "+(e.message?:"network error")}}
const val SUPABASE_TABLES_SQL="""create table if not exists public.ratings (
  id uuid primary key default gen_random_uuid(),
  app_id text not null,
  stars int not null check (stars between 1 and 5),
  review text default '',
  created_at timestamptz default now()
);
create table if not exists public.downloads (
  id uuid primary key default gen_random_uuid(),
  app_id text not null,
  created_at timestamptz default now()
);
create or replace view public.app_aggregates as
select a.app_id,
  (select avg(stars) from public.ratings r where r.app_id=a.app_id) as rating,
  (select count(*) from public.downloads d where d.app_id=a.app_id) as downloads
from (select app_id from public.ratings union select app_id from public.downloads) a;"""
const val SUPABASE_RLS_SQL="""alter table public.ratings enable row level security;
alter table public.downloads enable row level security;
create policy "anon insert ratings" on public.ratings
  for insert to anon with check (true);
create policy "anon select ratings" on public.ratings
  for select to anon using (true);
create policy "anon insert downloads" on public.downloads
  for insert to anon with check (true);
create policy "anon select downloads" on public.downloads
  for select to anon using (true);
grant select on public.app_aggregates to anon;"""
// Backend client: real HTTP calls, but ONLY when catalog backend.enabled=true and baseUrl is set.
fun backendPost(path:String,body:JSONObject):Boolean{
 if(!backendReady())return false
 return try{val c=URL(backendCfg.baseUrl.trimEnd('/')+path).openConnection() as HttpURLConnection
  c.requestMethod="POST";c.connectTimeout=8000;c.readTimeout=8000;c.doOutput=true
  c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("User-Agent","R2Store/1.4")
  c.outputStream.use{it.write(body.toString().toByteArray())}
  c.responseCode in 200..299}catch(e:Exception){false}}
fun backendPostRating(appId:String,stars:Int,review:String):Boolean=
 if(supabaseReady())try{supabaseReq("POST","/ratings",
  JSONObject().put("app_id",appId).put("stars",stars).put("review",review)).first in 200..299}
  catch(e:Exception){false}
 else backendPost("/apps/"+appId+"/ratings",JSONObject().put("stars",stars).put("review",review))
fun backendPostDownload(appId:String):Boolean=
 if(supabaseReady())try{supabaseReq("POST","/downloads",
  JSONObject().put("app_id",appId)).first in 200..299}catch(e:Exception){false}
 else backendPost("/apps/"+appId+"/downloads",JSONObject().put("appId",appId))
fun backendFetchAggregates(appId:String):JSONObject?{
 if(supabaseReady())return try{
  val (code,text)=supabaseReq("GET",
   "/app_aggregates?app_id=eq."+appId+"&select=rating,downloads",null)
  if(code!=200)null else{val arr=JSONArray(text)
   if(arr.length()==0)JSONObject().put("rating",0).put("downloads",0)
   else arr.getJSONObject(0)}}catch(e:Exception){null}
 if(!backendReady())return null
 return try{val c=URL(backendCfg.baseUrl.trimEnd('/')+"/apps/"+appId+"/aggregates")
   .openConnection() as HttpURLConnection
  c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","R2Store/1.4")
  if(c.responseCode!=200)null else JSONObject(c.inputStream.bufferedReader().readText())
 }catch(e:Exception){null}}
var catalogStoreVc=STORE_VC; var catalogStoreVn=STORE_VN
var catalogStoreSize=0L; var catalogStoreSha:String?=null
var catalogStoreUrl=STORE_LINK
fun parseCatalog(json:String):List<StoreApp>{
 try{val root=JSONObject(json)
  catalogStoreVc=root.optInt("storeVersionCode",STORE_VC)
  catalogStoreVn=root.optString("storeVersionName",STORE_VN)
  catalogStoreSize=root.optLong("storeSizeBytes",0)
  catalogStoreSha=root.optString("storeSha256").ifBlank{null}
  catalogStoreUrl=root.optString("storeDownloadUrl").ifBlank{STORE_LINK}}catch(e:Exception){}
 try{val b=JSONObject(json).optJSONObject("backend")
  backendCfg=if(b==null)BackendCfg() else BackendCfg(b.optBoolean("enabled",false),
   b.optString("baseUrl"),b.optString("note"))}catch(e:Exception){backendCfg=BackendCfg()}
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
   o.optLong("downloads",0),hist,o.optBoolean("devVerified",false),
   if(o.isNull("videoUrl"))"" else o.optString("videoUrl"),o.optString("shotsNote"))}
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
fun downloadsText(a:StoreApp,local:Int=0):String{val t=a.downloads+local
 return if(t<=0)"New" else "$t downloads"}

fun fetchCatalog():Pair<List<StoreApp>,Int>{
 val c=URL(CATALOG_URL).openConnection() as HttpURLConnection
 c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","R2Store/1.4")
 if(c.responseCode!=200)throw Exception("Server ${c.responseCode}")
 val json=c.inputStream.bufferedReader().readText()
 return parseCatalog(json) to JSONObject(json).optInt("storeVersionCode",STORE_VC)}
fun fetchCatalogCached(ctx:Context):Pair<List<StoreApp>,Int>{
 val c=URL(CATALOG_URL).openConnection() as HttpURLConnection
 c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","R2Store/1.4")
 if(c.responseCode!=200)throw Exception("Server ${c.responseCode}")
 val json=c.inputStream.bufferedReader().readText()
 try{File(ctx.filesDir,"catalog_cache.json").writeText(json)}catch(e:Exception){}
 return parseCatalog(json) to JSONObject(json).optInt("storeVersionCode",STORE_VC)}
fun isOnline(ctx:Context):Boolean=try{
 val cm=ctx.getSystemService(ConnectivityManager::class.java)
 val n=cm.activeNetwork; val caps=if(n==null)null else cm.getNetworkCapabilities(n)
 caps!=null&&(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||
  caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)||
  caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
}catch(e:Exception){false}
fun isOnWifi(ctx:Context):Boolean=try{
 val cm=ctx.getSystemService(ConnectivityManager::class.java)
 val n=cm.activeNetwork; val caps=if(n==null)null else cm.getNetworkCapabilities(n)
 caps!=null&&(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||
  caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
}catch(e:Exception){false}
fun pinHash(salt:String,pin:String):String=
 MessageDigest.getInstance("SHA-256").digest((salt+":"+pin).toByteArray())
  .joinToString(""){"%02x".format(it)}
fun qrBitmap(text:String,size:Int=640):Bitmap{
 val m=QRCodeWriter().encode(text,BarcodeFormat.QR_CODE,size,size)
 val bmp=Bitmap.createBitmap(size,size,Bitmap.Config.RGB_565)
 for(x in 0 until size)for(y in 0 until size)
  bmp.setPixel(x,y,if(m[x,y])android.graphics.Color.BLACK else android.graphics.Color.WHITE)
 return bmp}
data class Safety(val fileName:String,val actualSize:Long,val expectedSize:Long,
 val shaActual:String,val shaExpected:String?,val shaOk:Boolean?,val sizeOk:Boolean,
 val pkg:String,val version:String,val signer:String)
fun safetyCheck(ctx:Context,a:StoreApp,file:File):Safety{
 val md=MessageDigest.getInstance("SHA-256")
 file.inputStream().use{val b=ByteArray(64*1024);while(true){val n=it.read(b);if(n<0)break;md.update(b,0,n)}}
 val hex=md.digest().joinToString(""){"%02x".format(it)}
 var pkg="Unknown";var ver="Unknown";var signer="Not available"
 try{val flags=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES
   else @Suppress("DEPRECATION")PackageManager.GET_SIGNATURES
  val pi=ctx.packageManager.getPackageArchiveInfo(file.absolutePath,flags)
  if(pi!=null){pkg=pi.packageName?:"Unknown";ver=pi.versionName?:"Unknown"
   val certs=if(Build.VERSION.SDK_INT>=28)pi.signingInfo?.apkContentsSigners
    else @Suppress("DEPRECATION")pi.signatures
   val first=certs?.firstOrNull()
   if(first!=null)signer=MessageDigest.getInstance("SHA-256").digest(first.toByteArray())
    .joinToString(":"){"%02X".format(it)}}}
 catch(e:Exception){}
 return Safety(file.name,file.length(),a.sizeBytes,hex,a.sha,
  if(a.sha==null)null else hex==a.sha,a.sizeBytes<=0||file.length()==a.sizeBytes,pkg,ver,signer)}

fun installedVcOf(ctx:Context,pkg:String):Int=try{
 val pi=ctx.packageManager.getPackageInfo(pkg,0)
 if(Build.VERSION.SDK_INT>=28)pi.longVersionCode.toInt() else @Suppress("DEPRECATION")pi.versionCode
}catch(e:Exception){-1}

class UpdateWorker(ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
 override suspend fun doWork():Result=withContext(Dispatchers.IO){
  try{val (apps,storeVc)=fetchCatalog()
   val prefs=applicationContext.getSharedPreferences("r2store",Context.MODE_PRIVATE)
   val seenRaw=prefs.getString("seenApps","")?:""
   val seen=seenRaw.split("\n").mapNotNull{val p=it.split("=");if(p.size==2)p[0] to (p[1].toIntOrNull()?:0) else null}.toMap()
   val newApps=if(seen.isEmpty())emptyList() else apps.filter{it.id !in seen}
   val bumped=if(seen.isEmpty())emptyList() else apps.filter{(seen[it.id]?:0) in 1 until it.versionCode}
   prefs.edit().putString("seenApps",apps.joinToString("\n"){it.id+"="+it.versionCode}).apply()
   val updates=apps.filter{val v=installedVcOf(applicationContext,it.pkg);v>=0&&it.versionCode>v}
   val storeNew=storeVc>STORE_VC
   if(updates.isNotEmpty()||storeNew||newApps.isNotEmpty()||bumped.isNotEmpty()){
    val nm=applicationContext.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("updates","App updates",NotificationManager.IMPORTANCE_DEFAULT))
    val intent=Intent(applicationContext,MainActivity::class.java).putExtra("tab",3)
     .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pi=PendingIntent.getActivity(applicationContext,7,intent,
     PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val parts=mutableListOf<String>()
    if(storeNew)parts+="A new R2 Store version is available"
    if(newApps.isNotEmpty())parts+="New app: "+newApps.joinToString(", "){it.name}
    val updNames=(updates+bumped).distinctBy{it.id}
    if(updNames.isNotEmpty())parts+=updNames.joinToString(", "){it.name}+" update available"
    val text=parts.joinToString(" • ")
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
  try{val f=File(File(ctx.filesDir,"imgs").apply{mkdirs()},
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
 var offline by remember{mutableStateOf(false)}
 var catalogFromCache by remember{mutableStateOf(false)}
 var showPublish by remember{mutableStateOf(false)}
 var showCompare by remember{mutableStateOf(false)}
 var wifiOnly by remember{mutableStateOf(prefs.getBoolean("wifiOnly",false))}
 var pinEnabled by remember{mutableStateOf(prefs.getBoolean("pinEnabled",false))}
 var pinPromptFor by remember{mutableStateOf<File?>(null)}
 var selfApp by remember{mutableStateOf<StoreApp?>(null)}
 var storeVcSeen by remember{mutableStateOf(STORE_VC)}
 LaunchedEffect(Unit){supabaseUrl=prefs.getString("supabaseUrl","")?:""
  supabaseAnonKey=prefs.getString("supabaseAnonKey","")?:""}
 var qrText by remember{mutableStateOf<String?>(null)}
 var qrTitle by remember{mutableStateOf("")}
 var safetyFor by remember{mutableStateOf<Pair<StoreApp,File>?>(null)}
 var wishlist by remember{mutableStateOf(
  prefs.getStringSet("wishlist",emptySet())!!.toSet())}
 var accentName by remember{mutableStateOf(prefs.getString("accent","Blue")!!)}
 val localCounts=remember{mutableStateMapOf<String,Int>()}
 LaunchedEffect(Unit){ACCENTS.firstOrNull{it.first==accentName}?.let{accentState.value=it.second}
  profileNameState.value=prefs.getString("profileName","Gyan")!!.ifBlank{"Gyan"}
  profileColorState.value=prefs.getString("profileColor","Blue")!!
  prefs.all.forEach{(k,v)->if(k.startsWith("dlcount_")&&v is Int)
   localCounts[k.removePrefix("dlcount_")]=v}}
 fun toggleWish(a:StoreApp){wishlist=if(a.id in wishlist)wishlist-a.id else wishlist+a.id
  prefs.edit().putStringSet("wishlist",wishlist).apply()
  Toast.makeText(ctx,if(a.id in wishlist)"Saved to Wishlist" else "Removed from Wishlist",
   Toast.LENGTH_SHORT).show()}
 val downloads=remember{mutableStateMapOf<String,Dl>()}
 val queue=remember{mutableStateListOf<String>()}
 var activeDl by remember{mutableStateOf<String?>(null)}
 var autoUpdate by remember{mutableStateOf(prefs.getBoolean("autoUpdate",false))}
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
   val (parsed,svc)=fetchCatalogCached(ctx)
   withContext(Dispatchers.Main){if(parsed.isNotEmpty())apps=parsed;storeVcSeen=svc
    offline=false;catalogFromCache=false
    lastChecked=System.currentTimeMillis()
    prefs.edit().putLong("lastChecked",lastChecked).apply(); refresh++
    if(manual)Toast.makeText(ctx,"Catalog updated",Toast.LENGTH_SHORT).show()}
  }catch(e:Exception){withContext(Dispatchers.Main){offline=!isOnline(ctx)||true
    if(manual)Toast.makeText(ctx,
     if(isOnline(ctx))"Check failed: ${e.message}. Showing saved catalog."
     else "You are offline. Showing saved catalog.",Toast.LENGTH_LONG).show()}}
  finally{withContext(Dispatchers.Main){checking=false}}}}

 LaunchedEffect(Unit){
  val cache=File(ctx.filesDir,"catalog_cache.json")
  if(cache.exists()&&cache.length()>0){try{apps=parseCatalog(cache.readText())
   catalogFromCache=true}catch(e:Exception){
   apps=parseCatalog(ctx.assets.open("catalog.json").bufferedReader().readText())}}
  else apps=parseCatalog(ctx.assets.open("catalog.json").bufferedReader().readText())
  storeVcSeen=catalogStoreVc
  offline=!isOnline(ctx)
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

 var processQueue:()->Unit={}
 fun refreshQueuePositions(){queue.forEachIndexed{i,id->downloads[id]=Dl.Queued(i+1)}}
 fun cancelQueued(a:StoreApp){if(queue.remove(a.id)){downloads[a.id]=Dl.Idle
   refreshQueuePositions()
   Toast.makeText(ctx,a.name+" removed from download queue",Toast.LENGTH_SHORT).show()}}
 fun downloadNow(a:StoreApp){
  if(jobs[a.id]?.isActive==true)return
  activeDl=a.id;downloads[a.id]=Dl.Running(0)
  paused[a.id]=false
  jobs[a.id]=scope.launch(Dispatchers.IO){
   try{
    val dir=File(ctx.filesDir,"downloads").apply{mkdirs()}
    val part=File(dir,a.id+".part"); part.delete()
    var conn=URL(a.url).openConnection() as HttpURLConnection
    conn.instanceFollowRedirects=true;conn.connectTimeout=15000;conn.readTimeout=30000
    conn.setRequestProperty("User-Agent","R2Store/1.4")
    var code=conn.responseCode; var hops=0
    while(code in 300..399&&hops<6){val loc=conn.getHeaderField("Location")?:break;conn.disconnect()
     conn=URL(loc).openConnection() as HttpURLConnection;conn.instanceFollowRedirects=true
     conn.setRequestProperty("User-Agent","R2Store/1.4");code=conn.responseCode;hops++}
    if(code!=200)throw Exception("Server returned $code")
    val total=if(conn.contentLengthLong>0)conn.contentLengthLong else a.sizeBytes
    var done=0L; val buf=ByteArray(64*1024)
    var lastT=System.currentTimeMillis(); var lastBytes=0L; var speed=0.0
    conn.inputStream.use{input->part.outputStream().use{out->
     while(true){
      while(paused[a.id]==true){withContext(Dispatchers.Main){
        downloads[a.id]=Dl.Running((done*100/total).toInt(),true,0,-1)};delay(300)
       lastT=System.currentTimeMillis();lastBytes=done}
      if(!isActive){part.delete();withContext(Dispatchers.Main){activeDl=null;downloads[a.id]=Dl.Idle;processQueue()};return@launch}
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
    backendPostDownload(a.id)
    withContext(Dispatchers.Main){activeDl=null;downloads[a.id]=Dl.Done(apk)
     val n=(prefs.getInt("dlcount_"+a.id,0))+1
     prefs.edit().putInt("dlcount_"+a.id,n).apply();localCounts[a.id]=n
     safetyFor=a to apk}
   }catch(e:CancellationException){withContext(Dispatchers.Main){activeDl=null;downloads[a.id]=Dl.Idle;processQueue()}}
   catch(e:Exception){withContext(Dispatchers.Main){activeDl=null
     downloads[a.id]=Dl.Failed(e.message?:"Download failed");processQueue()}}
  }}

 fun enqueueDownload(a:StoreApp){
  if(wifiOnly&&!isOnWifi(ctx)){
   Toast.makeText(ctx,"Wi-Fi only downloads is ON and you are not on Wi-Fi. Download blocked to save mobile data. Connect to Wi-Fi or turn the toggle off in Profile.",
    Toast.LENGTH_LONG).show();return}
  if(jobs[a.id]?.isActive==true||a.id in queue){
   Toast.makeText(ctx,a.name+" is already downloading or queued",Toast.LENGTH_SHORT).show();return}
  if(activeDl==null&&safetyFor==null)downloadNow(a)
  else{queue+=a.id;refreshQueuePositions()
   Toast.makeText(ctx,a.name+" queued (#${queue.size}). Downloads run one by one.",
    Toast.LENGTH_SHORT).show()}}
 processQueue={
  if(activeDl==null&&safetyFor==null){
   val nextId=queue.firstOrNull()
   if(nextId!=null){queue.removeAt(0);refreshQueuePositions()
    val next=apps.firstOrNull{it.id==nextId}?:selfApp?.takeIf{it.id==nextId}
    if(next!=null)downloadNow(next) else processQueue()}}}
 LaunchedEffect(apps,autoUpdate){
  if(autoUpdate&&apps.isNotEmpty()){
   val pending=apps.filter{val v=installedVc(it.pkg)
    v>=0&&it.versionCode>v&&downloads[it.id] !is Dl.Done}
   if(pending.isNotEmpty()){pending.forEach{enqueueDownload(it)}
    Toast.makeText(ctx,"Auto-update: ${pending.size} update(s) queued. You confirm each install.",
     Toast.LENGTH_LONG).show()}}}
 fun act(a:StoreApp){
  if(downloads[a.id] is Dl.Queued){cancelQueued(a);return}
  actionFor(a,installedVc(a.pkg),downloads[a.id]?:Dl.Idle,ctx,
   {enqueueDownload(a)},{paused[a.id]=!(paused[a.id]?:false)},{jobs[a.id]?.cancel()},
   {(downloads[a.id] as? Dl.Done)?.let{safetyFor=a to it.file}})}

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

 fun selfUpdateApp():StoreApp=StoreApp("r2store-self","R2 Store","Gyan","Tools",
  "Store self-update","R2 Store update downloaded from the official store link.",
  "Update to R2 Store "+catalogStoreVn,"com.gyan.r2store",catalogStoreVn,
  catalogStoreVc,catalogStoreSize,catalogStoreUrl,"apk",catalogStoreSha,false,"",
  emptyList(),null,0,emptyList(),true,"","")
 fun startSelfUpdate(){val a=selfUpdateApp();selfApp=a;enqueueDownload(a)}
 val storeUpdateAvailable=storeVcSeen>STORE_VC
 val updates=apps.filter{val v=installedVc(it.pkg);v>=0&&it.versionCode>v}
 Box(Modifier.fillMaxSize().background(Bg)){
  AnimatedContent(targetState=detail?.id?:("tab"+tab),
   transitionSpec={slideInHorizontally(tween(320)){it/6}+fadeIn(tween(320)) togetherWith
    slideOutHorizontally(tween(320)){-it/6}+fadeOut(tween(220))},label="screen"){key->
   Box(Modifier.fillMaxSize()){
   if(showCompare){CompareScreen(apps,{showCompare=false},{detail=it;showCompare=false},
     {installedVc(it.pkg)},downloads,{act(it)},localCounts)}
   else if(showPublish){PublishScreen({showPublish=false})}
   else if(detail!=null){val d=detail!!
    val related=(apps.filter{it.id!=d.id&&it.cat==d.cat}+
     apps.filter{it.id!=d.id&&it.cat!=d.cat})
    DetailScreen(d,installedVc(d.pkg),downloads[d.id]?:Dl.Idle,{detail=null},{act(d)},{shareApp(d)},
     d.id in wishlist,{toggleWish(d)},localCounts[d.id]?:0,
     {qrTitle="Get "+d.name+" on R2 Store";qrText=STORE_LINK+"#app="+d.id},
     related,{detail=it},{installedVc(it.pkg)},downloads,{act(it)},wishlist,{toggleWish(it)},localCounts)
   }else{
    when(tab){
     0->HomeScreen(apps,cat,{cat=it},{detail=it},{installedVc(it.pkg)},downloads,{act(it)},{tab=1},
        offline,catalogFromCache,wishlist,{toggleWish(it)},localCounts,
        storeUpdateAvailable,catalogStoreVn,{startSelfUpdate()},
        downloads["r2store-self"]?:Dl.Idle)
     1->SearchScreen(apps,query,{query=it},{saveRecent(it.name);detail=it},recents,
        {query=it},{recents=emptyList();prefs.edit().remove("recents").apply()},
        {installedVc(it.pkg)},downloads,{act(it)},offline,wishlist,{toggleWish(it)},localCounts)
     2->AppsScreen(apps,cat,{cat=it},{detail=it},{installedVc(it.pkg)},downloads,{act(it)},ctx,
        offline,wishlist,{toggleWish(it)},localCounts,{showCompare=true})
     3->UpdatesScreen(updates,{detail=it},{enqueueDownload(it)},downloads,checking,lastChecked,
        offline,wishlist,{toggleWish(it)},localCounts,autoUpdate,
        {on->autoUpdate=on;prefs.edit().putBoolean("autoUpdate",on).apply()},
        {updates.forEach{enqueueDownload(it)}},
        queue.mapNotNull{id->apps.firstOrNull{it.id==id}},{cancelQueued(it)},
        storeUpdateAvailable,catalogStoreVn,{startSelfUpdate()},
        downloads["r2store-self"]?:Dl.Idle){checkUpdates(true)}
     else->ProfileScreen(apps.size,updates.size,checking,lastChecked,{checkUpdates(true)},{shareStore()},
        offline,catalogFromCache,accentName,{name->accentName=name
         ACCENTS.firstOrNull{it.first==name}?.let{accentState.value=it.second}
         prefs.edit().putString("accent",name).apply()},
        {showPublish=true},{qrTitle="Get R2 Store";qrText=STORE_LINK},wishlist.size,
        autoUpdate,{on->autoUpdate=on;prefs.edit().putBoolean("autoUpdate",on).apply()},
        wifiOnly,{on->wifiOnly=on;prefs.edit().putBoolean("wifiOnly",on).apply()},
        pinEnabled,{on->pinEnabled=on},
        storeUpdateAvailable,catalogStoreVn,{startSelfUpdate()},
        downloads["r2store-self"]?:Dl.Idle)
    }}}}
  if(detail==null&&!showPublish&&!showCompare)Dock(tab,updates.size){tab=it}
  if(!showPublish&&!showCompare&&(activeDl!=null||queue.isNotEmpty())){
   val activeApp=apps.firstOrNull{it.id==activeDl}?:selfApp?.takeIf{it.id==activeDl}
   Box(Modifier.fillMaxSize().padding(start=14.dp,end=14.dp,
    bottom=if(detail==null)104.dp else 16.dp),contentAlignment=Alignment.BottomCenter){
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Glass)
     .border(1.dp,Color(0x33FFFFFF),RoundedCornerShape(24.dp)).padding(14.dp)){
     Text("Download queue",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
     if(activeApp!=null){val dl=downloads[activeApp.id]
      Text("Downloading: ${activeApp.name}"+if(dl is Dl.Running)" — ${dl.pct}%" else "",
       color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))}
     queue.take(4).forEachIndexed{i,id->
      val qa=apps.firstOrNull{it.id==id}?:selfApp?.takeIf{it.id==id}
      if(qa!=null)Row(Modifier.fillMaxWidth().padding(top=4.dp),
       verticalAlignment=Alignment.CenterVertically){
       Text("#${i+1} waiting: ${qa.name}",color=Dim,fontSize=13.sp,
        modifier=Modifier.weight(1f))
       TextButton(onClick={cancelQueued(qa)}){
        Text("Cancel",color=Color(0xFFFF453A),fontSize=13.sp)}}}
     if(queue.size>4)Text("+ ${queue.size-4} more waiting",color=Dim,fontSize=12.sp)
     Text("One download at a time. A safety check is shown before each install.",
      color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=4.dp))}}}
  if(qrText!=null)QrDialog(qrTitle,qrText!!){qrText=null}
  if(safetyFor!=null){val (sa,sf)=safetyFor!!
   SafetyDialog(sa,sf,{safetyFor=null;processQueue()},
    {if(pinEnabled){pinPromptFor=sf;safetyFor=null}
     else{safetyFor=null;install(sf);processQueue()}})}
  if(pinPromptFor!=null)PinPromptDialog(
   onCancel={pinPromptFor=null;processQueue()},
   onOk={val f=pinPromptFor!!;pinPromptFor=null;install(f);processQueue()})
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
  Box(Modifier.size(40.dp).clip(CircleShape)
   .background(Brush.linearGradient(listOf(profileColor(),Color(0xFFBF5AF2)))),
   contentAlignment=Alignment.Center){
   Text(profileInitial(),color=Color.White,fontWeight=FontWeight.SemiBold)}}}

@Composable fun SearchPill(query:String,onQuery:(String)->Unit,enabled:Boolean=true,onClick:()->Unit={},onMic:(()->Unit)?=null){
 Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp).clip(RoundedCornerShape(26.dp))
  .background(Card).border(1.dp,Color(0x1AFFFFFF),RoundedCornerShape(26.dp))
  .clickable(enabled=!enabled){onClick()}.padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.Search,"Search",tint=Dim,modifier=Modifier.size(20.dp))
  if(enabled)TextField(value=query,onValueChange=onQuery,placeholder={Text("Search apps",color=Dim)},
   colors=TextFieldDefaults.colors(focusedContainerColor=Color.Transparent,unfocusedContainerColor=Color.Transparent,
    focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent,
    focusedTextColor=Ink,unfocusedTextColor=Ink),singleLine=true,modifier=Modifier.weight(1f))
  else Text("  Search apps",color=Dim,modifier=Modifier.padding(vertical=16.dp))
  if(onMic!=null)IconButton(onClick=onMic){
   Icon(Icons.Filled.Mic,"Voice search",tint=Accent,modifier=Modifier.size(22.dp))}}}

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
 val label=when(dl){is Dl.Queued->"Queued #${dl.pos}"
  is Dl.Running->if(dl.paused)"Resume ${dl.pct}%" else "${dl.pct}%  ❚❚"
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
  if(dl is Dl.Queued)Text("Tap to cancel",color=Dim,fontSize=11.sp,
   modifier=Modifier.padding(top=4.dp))
  if(dl is Dl.Failed)Text(dl.msg,color=Color(0xFFFF453A),fontSize=11.sp,
   modifier=Modifier.width(110.dp).padding(top=4.dp))}}

@Composable fun VerifiedBadge(compact:Boolean=false){
 Row(verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.Verified,"Verified developer",tint=Accent,
   modifier=Modifier.size(if(compact)16.dp else 18.dp))
  if(!compact)Text(" Verified developer",color=Accent,fontSize=13.sp,
   fontWeight=FontWeight.SemiBold)}}

@Composable fun AppCard(a:StoreApp,installed:Int,dl:Dl,onOpen:()->Unit,onAction:()->Unit,
 wished:Boolean=false,onWish:()->Unit={},local:Int=0){
 Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=5.dp).clip(RoundedCornerShape(22.dp))
  .background(Card).border(1.dp,Color(0x14FFFFFF),RoundedCornerShape(22.dp)).pressScale()
  .clickable{onOpen()}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
  AppIcon(a);Spacer(Modifier.width(14.dp))
  Column(Modifier.weight(1f)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text(a.name,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
    if(a.devVerified){Spacer(Modifier.width(5.dp));VerifiedBadge(compact=true)}}
   Text(a.sub,color=Dim,fontSize=13.sp)
   Text("${ratingText(a)}  •  ${downloadsText(a,local)}  •  ${fmtSize(a.sizeBytes)}",color=Dim,fontSize=12.sp)}
  IconButton(onClick=onWish,modifier=Modifier.size(36.dp)){
   Icon(if(wished)Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
    if(wished)"Saved to Wishlist" else "Save to Wishlist",
    tint=if(wished)Color(0xFFFF375F) else Dim,modifier=Modifier.size(20.dp))}
  ActionButton(a,installed,dl,onAction)}}

@Composable fun OfflineBanner(offline:Boolean,fromCache:Boolean){
 if(offline||fromCache)Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(18.dp)).background(Color(0xFF2A2110))
  .border(1.dp,Color(0x55FF9F0A),RoundedCornerShape(18.dp)).padding(12.dp),
  verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.CloudOff,"Offline",tint=Color(0xFFFF9F0A),modifier=Modifier.size(20.dp))
  Text(if(offline)"  You are offline. Showing the saved catalog and saved images. Downloads need internet."
   else "  Showing saved catalog while we check for updates.",
   color=Ink,fontSize=12.sp)}}

@Composable fun HomeScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,onSearch:()->Unit,
 offline:Boolean=false,fromCache:Boolean=false,wishlist:Set<String> = emptySet(),
 onWish:(StoreApp)->Unit={},localCounts:Map<String,Int> = emptyMap(),
 storeUpdate:Boolean=false,storeVn:String="",onSelfUpdate:()->Unit={},
 selfDl:Dl=Dl.Idle){
 val featured=apps.firstOrNull{it.featured}?:apps.firstOrNull()
 val list=apps.filter{cat=="All"||it.cat==cat}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();OfflineBanner(offline,fromCache)
   if(storeUpdate)StoreUpdateBanner(storeVn,selfDl,onSelfUpdate)
   SearchPill("",{},enabled=false,onClick=onSearch)}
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
    Row(verticalAlignment=Alignment.CenterVertically){
     Text(featured.name,color=Ink,fontSize=30.sp,fontWeight=FontWeight.Bold)
     if(featured.devVerified){Spacer(Modifier.width(8.dp));VerifiedBadge()}}
    Text(featured.about,color=Dim,fontSize=14.sp)
    Text("${ratingText(featured)}  •  ${downloadsText(featured,localCounts[featured.id]?:0)}  •  ${featured.versionName}  •  ${fmtSize(featured.sizeBytes)}",
     color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=10.dp))
    Row{ActionButton(featured,installed(featured),downloads[featured.id]?:Dl.Idle){onAction(featured)}
     Spacer(Modifier.width(10.dp))
     OutlinedButton(onClick={onOpen(featured)},shape=RoundedCornerShape(20.dp)){Text("Details",color=Ink)}}}}}}}
  item{Text("Top charts",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,16.dp,20.dp,2.dp))
   Text("Ranked by catalog starting download counts plus downloads on this device. There is no server download count yet, so this is not a worldwide chart.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))}
  itemsIndexed(apps.sortedWith(compareByDescending<StoreApp>{
    it.downloads+(localCounts[it.id]?:0)}.thenBy{it.name})){i,a->
   Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=5.dp)
    .clip(RoundedCornerShape(22.dp)).background(Card)
    .border(1.dp,Color(0x14FFFFFF),RoundedCornerShape(22.dp)).pressScale()
    .clickable{onOpen(a)}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.size(34.dp).clip(CircleShape)
     .background(if(i==0)Accent else Card2),contentAlignment=Alignment.Center){
     Text("${i+1}",color=if(i==0)Color.Black else Ink,fontWeight=FontWeight.Bold,fontSize=15.sp)}
    Spacer(Modifier.width(12.dp));AppIcon(a,48);Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Text(a.name,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
      if(a.devVerified){Spacer(Modifier.width(5.dp));VerifiedBadge(compact=true)}}
     Text("${a.cat}  •  ${downloadsText(a,localCounts[a.id]?:0)}",color=Dim,fontSize=12.sp)}
    ActionButton(a,installed(a),downloads[a.id]?:Dl.Idle){onAction(a)}}}
  item{CategorySwitch(cat,onCat)
   Text(if(cat=="All")"All apps" else cat,color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,8.dp,20.dp,4.dp))}
  itemsIndexed(list){i,a->EnterAnim(i+1){
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
    a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}
  if(list.isEmpty())item{Text("No apps in this category yet.",color=Dim,modifier=Modifier.padding(20.dp))}}}

@Composable fun Chip(text:String,onClick:()->Unit){
 Box(Modifier.clip(RoundedCornerShape(18.dp)).background(Card2)
  .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(18.dp)).pressScale()
  .clickable{onClick()}.padding(horizontal=14.dp,vertical=8.dp)){
  Text(text,color=Ink,fontSize=13.sp)}}

@Composable fun SearchScreen(apps:List<StoreApp>,query:String,onQuery:(String)->Unit,onOpen:(StoreApp)->Unit,
 recents:List<String>,onPick:(String)->Unit,onClearRecents:()->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,
 offline:Boolean=false,wishlist:Set<String> = emptySet(),onWish:(StoreApp)->Unit={},
 localCounts:Map<String,Int> = emptyMap()){
 val list=apps.filter{query.isBlank()||(it.name+" "+it.sub+" "+it.cat).contains(query,true)}
 val ctx=LocalContext.current
 val voiceLauncher=rememberLauncherForActivityResult(
  ActivityResultContracts.StartActivityForResult()){res->
  val spoken=res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
   ?.firstOrNull()
  if(!spoken.isNullOrBlank())onQuery(spoken)
  else if(res.resultCode==android.app.Activity.RESULT_OK)
   Toast.makeText(ctx,"Could not hear that. Try again or type your search.",
    Toast.LENGTH_SHORT).show()}
 fun startVoiceSearch(){
  try{val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   intent.putExtra(RecognizerIntent.EXTRA_PROMPT,"Say an app name")
   voiceLauncher.launch(intent)}
  catch(e:Exception){Toast.makeText(ctx,
   "Voice search is not available on this phone (no speech recognizer found). Type your search instead.",
   Toast.LENGTH_LONG).show()}}
 val suggestions=if(query.isBlank())emptyList() else
  (apps.map{it.name}+apps.map{it.cat}.distinct())
   .filter{it.contains(query,true)&&!it.equals(query,true)}.distinct().take(6)
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();OfflineBanner(offline,false);SearchPill(query,onQuery,onMic={startVoiceSearch()})}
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
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
    a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}
  if(list.isEmpty())item{Text("No app found for \"$query\".",color=Dim,modifier=Modifier.padding(20.dp))}}}

@Composable fun AppsScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,ctx:Context,
 offline:Boolean=false,wishlist:Set<String> = emptySet(),onWish:(StoreApp)->Unit={},
 localCounts:Map<String,Int> = emptyMap(),onCompare:()->Unit={}){
 var mode by remember{mutableStateOf("All Apps")}
 val mine=apps.filter{installed(it)>=0}
 val wished=apps.filter{it.id in wishlist}
 val list=when(mode){"My Apps"->mine;"Wishlist"->wished
  else->apps.filter{cat=="All"||it.cat==cat}}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();OfflineBanner(offline,false)
   Row(Modifier.padding(horizontal=20.dp,vertical=4.dp)){
    OutlinedButton(onClick=onCompare,shape=RoundedCornerShape(20.dp)){
     Icon(Icons.Filled.Compare,"Compare apps",tint=Ink,modifier=Modifier.size(18.dp))
     Text("  Compare two apps",color=Ink)}}
   Segmented(listOf("All Apps","My Apps","Wishlist"),mode){mode=it}
   when(mode){"All Apps"->CategorySwitch(cat,onCat)
    "My Apps"->Text("${mine.size} installed from R2 Store",color=Dim,fontSize=13.sp,
     modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))
    else->Text("${wished.size} saved app(s). Tap the heart on any app to save or remove it.",
     color=Dim,fontSize=13.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))}}
  itemsIndexed(list){i,a->EnterAnim(i){Column{
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
    a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)
   if(mode=="My Apps"){
    val size=try{File(ctx.packageManager.getApplicationInfo(a.pkg,0).sourceDir).length()}catch(e:Exception){0L}
    Row(Modifier.padding(horizontal=24.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
     Text("Installed ${a.versionName}  •  App size ${fmtSize(size)}",color=Dim,fontSize=12.sp)
     Spacer(Modifier.weight(1f))
     TextButton(onClick={ctx.startActivity(Intent(Intent.ACTION_DELETE,
       Uri.parse("package:"+a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}){
      Text("Uninstall",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}}
  if(list.isEmpty())item{Text(
   when(mode){"My Apps"->"No R2 Store apps installed yet."
    "Wishlist"->"Your wishlist is empty. Tap the heart on an app to save it here."
    else->"No apps in this category yet."},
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

@Composable fun AutoUpdateRow(autoUpdate:Boolean,onAutoUpdate:(Boolean)->Unit){
 Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text("Auto-update",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    Text("When on, R2 Store checks on launch (and every 12 hours) and queues update downloads one by one.",
     color=Dim,fontSize=12.sp)}
   Switch(checked=autoUpdate,onCheckedChange=onAutoUpdate,
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,checkedTrackColor=Green))}
  Text("Android does not allow silent installs without a privileged system permission, so R2 Store cannot install by itself. Each downloaded update shows the safety check and you confirm the install.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}}

@Composable fun StorageCleaner(){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 val files=remember(refresh){val dir=File(ctx.filesDir,"downloads")
  (dir.listFiles()?.toList()?:emptyList()).sortedByDescending{it.length()}}
 val total=files.sumOf{it.length()}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Text("Storage cleaner",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
  Text("Downloaded APK files kept by R2 Store. Deleting them does not uninstall any app; the app can be downloaded again.",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(10.dp))
  if(files.isEmpty())Text("No downloaded files. Nothing to clean.",color=Dim,fontSize=13.sp)
  else{
   Text("${files.size} file(s)  •  ${fmtSize(total)} reclaimable",
    color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
   files.forEach{f->
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
     Column(Modifier.weight(1f)){
      Text(f.name,color=Ink,fontSize=13.sp)
      Text(fmtSize(f.length())+"  ("+f.length()+" bytes)",color=Dim,fontSize=12.sp)}
     TextButton(onClick={if(f.delete()){refresh++
       Toast.makeText(ctx,"Deleted "+f.name,Toast.LENGTH_SHORT).show()}}){
      Text("Delete",color=Color(0xFFFF453A),fontSize=13.sp)}}}
   Spacer(Modifier.height(8.dp))
   Button(onClick={var n=0;files.forEach{if(it.delete())n++};refresh++
     Toast.makeText(ctx,"Deleted $n file(s), freed ${fmtSize(total)}",Toast.LENGTH_SHORT).show()},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFFF453A),contentColor=Color.White),
    shape=RoundedCornerShape(18.dp)){
    Text("Delete all (${fmtSize(total)})",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}}

@Composable fun VideoPreview(url:String){
 var player by remember{mutableStateOf<VideoView?>(null)}
 var playing by remember{mutableStateOf(false)}
 DisposableEffect(url){onDispose{try{player?.stopPlayback()}catch(e:Exception){}}}
 Column{
  AndroidView(factory={c->VideoView(c).apply{
    setVideoURI(Uri.parse(url))
    setMediaController(MediaController(c).also{it.setAnchorView(this)})
    setOnPreparedListener{seekTo(1)}
    setOnCompletionListener{playing=false}
    player=this}},
   modifier=Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(20.dp))
    .background(Color.Black))
  Spacer(Modifier.height(10.dp))
  Row{
   Button(onClick={val v=player;if(v!=null){
      if(v.isPlaying){v.pause();playing=false}else{v.start();playing=true}}},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
    shape=RoundedCornerShape(18.dp)){
    Icon(if(playing)Icons.Filled.Pause else Icons.Filled.PlayArrow,
     if(playing)"Pause" else "Play",modifier=Modifier.size(18.dp))
    Text(if(playing)"  Pause" else "  Play preview",fontWeight=FontWeight.SemiBold)}}}}

@Composable fun UpdatesScreen(updates:List<StoreApp>,onOpen:(StoreApp)->Unit,
 onUpdate:(StoreApp)->Unit,downloads:Map<String,Dl>,
 checking:Boolean,lastChecked:Long,offline:Boolean=false,
 wishlist:Set<String> = emptySet(),onWish:(StoreApp)->Unit={},
 localCounts:Map<String,Int> = emptyMap(),autoUpdate:Boolean=false,
 onAutoUpdate:(Boolean)->Unit={},onUpdateAll:()->Unit={},
 queuedApps:List<StoreApp> = emptyList(),onCancelQueued:(StoreApp)->Unit={},
 storeUpdate:Boolean=false,storeVn:String="",onSelfUpdate:()->Unit={},
 selfDl:Dl=Dl.Idle,
 onCheck:()->Unit){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();OfflineBanner(offline,false)
   if(storeUpdate)StoreUpdateBanner(storeVn,selfDl,onSelfUpdate)
   Text("Updates",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
   modifier=Modifier.padding(20.dp,10.dp,20.dp,4.dp));CheckRow(checking,lastChecked,onCheck)
   Text("Delta (partial) updates: not available. R2 Store downloads the full APK, because no patch files are published for these apps.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))
   AutoUpdateRow(autoUpdate,onAutoUpdate)
   if(updates.size>1)Button(onClick=onUpdateAll,modifier=Modifier.padding(horizontal=20.dp,vertical=6.dp).pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
    shape=RoundedCornerShape(18.dp)){
    Text("Update all (${updates.size}) — queued one by one",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   if(queuedApps.isNotEmpty())Column(Modifier.padding(horizontal=20.dp,vertical=4.dp)){
    Text("Waiting in download queue",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
    queuedApps.forEachIndexed{i,a->
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
      Text("#${i+1}  ${a.name}",color=Dim,fontSize=13.sp,modifier=Modifier.weight(1f))
      TextButton(onClick={onCancelQueued(a)}){
       Text("Cancel",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}
  if(updates.isEmpty())item{Column(Modifier.padding(20.dp)){
   Icon(Icons.Filled.CheckCircle,"ok",tint=Green,modifier=Modifier.size(40.dp))
   Text("All apps are up to date.",color=Dim,modifier=Modifier.padding(top=10.dp))}}
  itemsIndexed(updates){i,a->EnterAnim(i){
   AppCard(a,0,downloads[a.id]?:Dl.Idle,{onOpen(a)},{onUpdate(a)},
    a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}}}

@Composable fun LocalProfileCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var nameDraft by remember{mutableStateOf(profileNameState.value)}
 var colorDraft by remember{mutableStateOf(profileColorState.value)}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Text("Local profile",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
  Text("Your name and avatar colour, saved only on this phone. Profile and wishlist sync across devices: NOT CONFIGURED (no account backend yet).",
   color=Dim,fontSize=13.sp)
  Spacer(Modifier.height(12.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(52.dp).clip(CircleShape)
    .background(Brush.linearGradient(listOf(
     ACCENTS.firstOrNull{it.first==colorDraft}?.second?:Accent,Color(0xFFBF5AF2)))),
    contentAlignment=Alignment.Center){
    Text(nameDraft.trim().firstOrNull()?.uppercase()?:"G",
     color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)}
   Spacer(Modifier.width(14.dp))
   OutlinedTextField(value=nameDraft,onValueChange={nameDraft=it.take(30)},
    placeholder={Text("Your name",color=Dim)},singleLine=true,modifier=Modifier.weight(1f),
    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
     focusedBorderColor=Accent,unfocusedBorderColor=Color(0x33FFFFFF)))}
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
   ACCENTS.forEach{(name,color)->
    Column(horizontalAlignment=Alignment.CenterHorizontally){
     Box(Modifier.size(40.dp).clip(CircleShape).background(color)
      .border(if(colorDraft==name)3.dp else 1.dp,
       if(colorDraft==name)Ink else Color(0x33FFFFFF),CircleShape)
      .pressScale().clickable{colorDraft=name},contentAlignment=Alignment.Center){
      if(colorDraft==name)Icon(Icons.Filled.Check,name,tint=Color.Black,
       modifier=Modifier.size(18.dp))}
     Text(name,color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=4.dp))}}}
  Spacer(Modifier.height(12.dp))
  Button(onClick={val n=nameDraft.trim().ifBlank{"Gyan"}
    profileNameState.value=n;profileColorState.value=colorDraft
    prefs.edit().putString("profileName",n).putString("profileColor",colorDraft).apply()
    Toast.makeText(ctx,"Profile saved on this device",Toast.LENGTH_SHORT).show()},
   modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
   shape=RoundedCornerShape(18.dp)){
   Text("Save profile",fontWeight=FontWeight.SemiBold)}}}

@Composable fun ProfileScreen(total:Int,updates:Int,checking:Boolean,lastChecked:Long,
 onCheck:()->Unit,onShareStore:()->Unit,offline:Boolean=false,fromCache:Boolean=false,
 accentName:String="Blue",onAccent:(String)->Unit={},onPublish:()->Unit={},
 onQr:()->Unit={},wishlistCount:Int=0,autoUpdate:Boolean=false,
 onAutoUpdate:(Boolean)->Unit={},wifiOnly:Boolean=false,
 onWifiOnly:(Boolean)->Unit={},pinEnabled:Boolean=false,
 onPinEnabled:(Boolean)->Unit={},storeUpdate:Boolean=false,
 storeVn:String="",onSelfUpdate:()->Unit={},selfDl:Dl=Dl.Idle){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();OfflineBanner(offline,fromCache)
  Column(Modifier.padding(20.dp).clip(RoundedCornerShape(24.dp)).background(Card).padding(20.dp)){
   Box(Modifier.size(64.dp).clip(CircleShape)
    .background(Brush.linearGradient(listOf(profileColor(),Color(0xFFBF5AF2)))),
    contentAlignment=Alignment.Center){
    Text(profileInitial(),color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Bold)}
   Text(profileNameState.value,color=Ink,fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
   Text("Developer  •  $total apps published  •  $updates update(s) available",color=Dim,fontSize=14.sp)
   Spacer(Modifier.height(14.dp))
   Text("R2 Store downloads apps directly from Gyan's GitHub. Android will ask once to allow installs from R2 Store.",
    color=Dim,fontSize=13.sp)
   Spacer(Modifier.height(14.dp))
   Row{OutlinedButton(onClick=onShareStore,shape=RoundedCornerShape(20.dp)){
     Icon(Icons.Filled.Share,"Share",tint=Ink,modifier=Modifier.size(18.dp))
     Text("  Share R2 Store",color=Ink)}
    Spacer(Modifier.width(10.dp))
    OutlinedButton(onClick=onQr,shape=RoundedCornerShape(20.dp)){
     Icon(Icons.Filled.QrCode2,"QR code",tint=Ink,modifier=Modifier.size(18.dp))
     Text("  QR code",color=Ink)}}}}
  item{CheckRow(checking,lastChecked,onCheck)}
  if(storeUpdate)item{StoreUpdateBanner(storeVn,selfDl,onSelfUpdate)}
  item{LocalProfileCard()}
  item{DownloadSettingsCard(wifiOnly,onWifiOnly)}
  item{ParentalPinCard(pinEnabled,onPinEnabled)}
  item{NotificationsCard()}
  item{SupabaseSetupCard()}
  item{AutoUpdateRow(autoUpdate,onAutoUpdate)}
  item{StorageCleaner()}
  item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
    .background(Card).padding(20.dp)){
   Text("Reviews & downloads backend",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
   Text(backendStatusText(),color=Dim,fontSize=13.sp)}}
  item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
    .background(Card).padding(20.dp)){
   Text("Glass accent colour",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
   Text("Choose the accent used across R2 Store. Saved on this device.",color=Dim,fontSize=13.sp)
   Spacer(Modifier.height(12.dp))
   Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
    ACCENTS.forEach{(name,color)->
     Column(horizontalAlignment=Alignment.CenterHorizontally){
      Box(Modifier.size(42.dp).clip(CircleShape).background(color)
       .border(if(accentName==name)3.dp else 1.dp,
        if(accentName==name)Ink else Color(0x33FFFFFF),CircleShape)
       .pressScale().clickable{onAccent(name)},contentAlignment=Alignment.Center){
       if(accentName==name)Icon(Icons.Filled.Check,name,tint=Color.Black,
        modifier=Modifier.size(20.dp))}
      Text(name,color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=4.dp))}}}}}
  item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
    .background(Card).padding(20.dp)){
   Text("Wishlist",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
   Text("$wishlistCount app(s) saved. Open Apps, then Wishlist, to see them.",color=Dim,fontSize=13.sp)}}
  item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
    .background(Card).padding(20.dp)){
   Text("Developer publish panel",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
   Text("Build a catalog entry for a new app or update, then add it to catalog.json in the Rout-Pro/r2-store GitHub repo. No password or token is asked for or stored.",
    color=Dim,fontSize=13.sp)
   Spacer(Modifier.height(12.dp))
   Button(onClick=onPublish,modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Accent,contentColor=Color.Black),
    shape=RoundedCornerShape(20.dp)){
    Text("Open publish panel",fontWeight=FontWeight.SemiBold)}}}
  item{Text("R2 Store v1.4.0",color=Dim,fontSize=12.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=6.dp))}}}

@Composable fun DetailScreen(a:StoreApp,installed:Int,dl:Dl,onBack:()->Unit,onAction:()->Unit,onShare:()->Unit,
 wished:Boolean=false,onWish:()->Unit={},local:Int=0,onQr:()->Unit={},
 related:List<StoreApp> = emptyList(),onOpenRelated:(StoreApp)->Unit={},
 installedOf:(StoreApp)->Int={-1},downloadsMap:Map<String,Dl> = emptyMap(),
 onActionApp:(StoreApp)->Unit={},wishlistSet:Set<String> = emptySet(),
 onWishApp:(StoreApp)->Unit={},localCountsMap:Map<String,Int> = emptyMap()){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var myRating by remember(a.id){mutableStateOf(prefs.getInt("rating_"+a.id,0))}
 var myReview by remember(a.id){mutableStateOf(prefs.getString("review_"+a.id,"")!!)}
 var reviewDraft by remember(a.id){mutableStateOf(myReview)}
 var fullShot by remember{mutableStateOf<String?>(null)}
 val scope=rememberCoroutineScope()
 var aggText by remember(a.id){mutableStateOf("")}
 LaunchedEffect(a.id){if(backendReady()){
  val agg=withContext(Dispatchers.IO){backendFetchAggregates(a.id)}
  if(agg!=null)aggText="Server rating: "+agg.optDouble("rating",0.0)+
   "  •  Server downloads: "+agg.optLong("downloads",0)}}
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
    IconButton(onClick=onWish){Icon(
     if(wished)Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
     if(wished)"Saved to Wishlist" else "Save to Wishlist",
     tint=if(wished)Color(0xFFFF375F) else Ink)}
    IconButton(onClick=onQr){Icon(Icons.Filled.QrCode2,"QR code",tint=Ink)}
    IconButton(onClick=onShare){Icon(Icons.Filled.Share,"Share",tint=Ink)}}
   if(a.banner.isNotBlank())
    RemoteImage(a.banner,Modifier.fillMaxWidth().padding(horizontal=20.dp).height(180.dp)
     .clip(RoundedCornerShape(24.dp)))
   Column(Modifier.padding(horizontal=20.dp)){
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment=Alignment.CenterVertically){AppIcon(a,76);Spacer(Modifier.width(16.dp))
     Column{Text(a.name,color=Ink,fontSize=26.sp,fontWeight=FontWeight.Bold)
      Text(a.sub,color=Dim)
      Row(verticalAlignment=Alignment.CenterVertically){
       Text("by ${a.dev}",color=Accent,fontSize=13.sp)
       if(a.devVerified){Spacer(Modifier.width(8.dp));VerifiedBadge()}}
      if(a.devVerified)Text("Verified developer means this app is published by the store owner (Gyan) in this catalog.",
       color=Dim,fontSize=12.sp)}}
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp),
     horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Rating",if(myRating>0)"★ $myRating (yours)" else ratingText(a))
     Stat("Downloads",downloadsText(a,local))
     Stat("Size",fmtSize(a.sizeBytes));Stat("Version",a.versionName)}
    Text(if(supabaseReady())"Downloads shown = catalog starting value (${a.downloads}) + downloads on this device ($local). Server totals from your Supabase project are shown in the rating section below when available." else "Downloads shown = catalog starting value (${a.downloads}) + downloads on this device ($local). There is no server download count yet.",
     color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp),
     horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Category",a.cat)
     Stat("Status",when{installed<0->"Not installed";installed<a.versionCode->"Update available";else->"Installed"})}
    Spacer(Modifier.height(18.dp))
    Row(verticalAlignment=Alignment.CenterVertically){
     ActionButton(a,installed,dl,onAction);Spacer(Modifier.width(10.dp))
     OutlinedButton(onClick=onWish,shape=RoundedCornerShape(20.dp)){
      Icon(if(wished)Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,"Wishlist",
       tint=if(wished)Color(0xFFFF375F) else Ink,modifier=Modifier.size(18.dp))
      Text(if(wished)"  Saved" else "  Wishlist",color=Ink)}
     Spacer(Modifier.width(10.dp))
     OutlinedButton(onClick=onShare,shape=RoundedCornerShape(20.dp)){
      Icon(Icons.Filled.Share,"Share",tint=Ink,modifier=Modifier.size(18.dp))
      Text("  Share",color=Ink)}}
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Icon(Icons.Filled.VerifiedUser,"Safety",tint=Green,modifier=Modifier.size(20.dp))
      Text("  Safety check before install",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)}
     Text("Expected size: ${fmtSize(a.sizeBytes)} (${a.sizeBytes} bytes)",color=Dim,fontSize=13.sp,
      modifier=Modifier.padding(top=8.dp))
     Text("Catalog SHA-256: "+(a.sha?:"Not listed in catalog"),color=Dim,fontSize=12.sp)
     Text("Source: "+(try{URL(a.url).host}catch(e:Exception){"Unknown"}),color=Dim,fontSize=13.sp)
     Text("After download, R2 Store checks the file size and SHA-256, reads the app signature, and shows the result before you install. Delta (partial) updates are not available; updates download the full APK.",
      color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))}}}
  if(a.shots.isNotEmpty())item{
   Text("Screenshots",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,22.dp,20.dp,8.dp))
   if(a.shotsNote.isNotBlank())Text(a.shotsNote,color=Dim,fontSize=12.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp),
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    items(a.shots){s->RemoteImage(s,Modifier.width(150.dp).height(280.dp)
     .clip(RoundedCornerShape(20.dp)).pressScale().clickable{fullShot=s})}}}
  item{Column(Modifier.padding(horizontal=20.dp)){
    Text("Video preview",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=22.dp,bottom=8.dp))
    if(a.videoUrl.isNotBlank())VideoPreview(a.videoUrl)
    else Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)
     .padding(16.dp),verticalAlignment=Alignment.CenterVertically){
     Icon(Icons.Filled.PlayCircle,"No video preview",tint=Dim,modifier=Modifier.size(24.dp))
     Text("  No video preview yet for this app.",color=Dim,fontSize=14.sp)}}}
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
    Text("Your rating (on this device)",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=22.dp,bottom=4.dp))
    Text(backendStatusText(),color=Dim,fontSize=13.sp)
    if(aggText.isNotBlank())Text(aggText,color=Ink,fontSize=13.sp,
     modifier=Modifier.padding(top=4.dp))
    Row(Modifier.padding(vertical=8.dp)){
     for(i in 1..5)IconButton(onClick={myRating=i
       prefs.edit().putInt("rating_"+a.id,i).apply()
       if(backendReady())scope.launch(Dispatchers.IO){
        val ok=backendPostRating(a.id,i,myReview)
        withContext(Dispatchers.Main){Toast.makeText(ctx,
         if(ok)"Rating sent to server" else "Could not reach reviews server; saved on device",
         Toast.LENGTH_SHORT).show()}}}){
      Icon(if(i<=myRating)Icons.Filled.Star else Icons.Filled.StarBorder,"$i star",
       tint=if(i<=myRating)Color(0xFFFFD60A) else Dim,modifier=Modifier.size(32.dp))}}
    OutlinedTextField(value=reviewDraft,onValueChange={reviewDraft=it},
     placeholder={Text("Write your review (saved on this device)",color=Dim)},
     modifier=Modifier.fillMaxWidth(),minLines=2,
     colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
      focusedBorderColor=Accent,unfocusedBorderColor=Color(0x33FFFFFF)))
    Spacer(Modifier.height(10.dp))
    Row{Button(onClick={myReview=reviewDraft.trim()
       prefs.edit().putString("review_"+a.id,myReview).apply()
       if(backendReady())scope.launch(Dispatchers.IO){
        val ok=backendPostRating(a.id,myRating,myReview)
        withContext(Dispatchers.Main){Toast.makeText(ctx,
         if(ok)"Review sent to server" else "Could not reach reviews server; saved on device",
         Toast.LENGTH_SHORT).show()}}
       else Toast.makeText(ctx,"Review saved on this device",Toast.LENGTH_SHORT).show()},
      colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
      shape=RoundedCornerShape(18.dp)){Text("Save review",fontWeight=FontWeight.SemiBold)}
     if(myReview.isNotBlank()){Spacer(Modifier.width(10.dp))
      OutlinedButton(onClick={myReview="";reviewDraft="";myRating=0
        prefs.edit().remove("review_"+a.id).remove("rating_"+a.id).apply()},
       shape=RoundedCornerShape(18.dp)){Text("Delete",color=Ink)}}}
    if(myReview.isNotBlank())Column(Modifier.fillMaxWidth().padding(top=12.dp)
      .clip(RoundedCornerShape(18.dp)).background(Card).padding(14.dp)){
     Text("Your review (on this device)",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
     if(myRating>0)Text("★".repeat(myRating),color=Color(0xFFFFD60A),fontSize=15.sp)
     Text(myReview,color=Dim,fontSize=14.sp,modifier=Modifier.padding(top=4.dp))}
    Text("Package: ${a.pkg}",color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=20.dp))}}
  if(related.isNotEmpty()){
   item{Text("Related apps",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(20.dp,22.dp,20.dp,4.dp))
    Text("Same category first, then other apps by Gyan.",color=Dim,fontSize=12.sp,
     modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))}
   items(related){r->
    AppCard(r,installedOf(r),downloadsMap[r.id]?:Dl.Idle,{onOpenRelated(r)},{onActionApp(r)},
     r.id in wishlistSet,{onWishApp(r)},localCountsMap[r.id]?:0)}}}}

@Composable fun Stat(label:String,value:String){Column(horizontalAlignment=Alignment.CenterHorizontally){
 Text(value,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
 Text(label,color=Dim,fontSize=11.sp)}}

@Composable fun QrDialog(title:String,text:String,onClose:()->Unit){
 val ctx=LocalContext.current
 val bmp=remember(text){try{qrBitmap(text)}catch(e:Exception){null}}
 Dialog(onDismissRequest=onClose){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)
   .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(26.dp)).padding(22.dp),
   horizontalAlignment=Alignment.CenterHorizontally){
   Text(title,color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)
   Text("Scan with a phone camera. The QR code is made inside R2 Store; no external service is used.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=8.dp))
   if(bmp!=null)Image(bmp.asImageBitmap(),"QR code",
    Modifier.size(240.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(8.dp))
   else Text("Could not make a QR code for this link.",color=Color(0xFFFF453A))
   Text(text,color=Dim,fontSize=12.sp,modifier=Modifier.padding(vertical=10.dp))
   Row{
    OutlinedButton(onClick={
      val cm=ctx.getSystemService(ClipboardManager::class.java)
      cm.setPrimaryClip(ClipData.newPlainText("R2 Store link",text))
      Toast.makeText(ctx,"Link copied",Toast.LENGTH_SHORT).show()},
     shape=RoundedCornerShape(18.dp)){Text("Copy link",color=Ink)}
    Spacer(Modifier.width(10.dp))
    Button(onClick={ctx.startActivity(Intent.createChooser(
       Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT,title+":\n"+text),"Share"))},
     colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
     shape=RoundedCornerShape(18.dp)){Text("Share",fontWeight=FontWeight.SemiBold)}
    Spacer(Modifier.width(10.dp))
    TextButton(onClick=onClose){Text("Close",color=Ink)}}}}}

@Composable fun SafetyDialog(a:StoreApp,file:File,onCancel:()->Unit,onInstall:()->Unit){
 var safety by remember(file){mutableStateOf<Safety?>(null)}
 val ctx=LocalContext.current
 LaunchedEffect(file,ctx){if(safety==null)safety=withContext(Dispatchers.IO){
  try{safetyCheck(ctx,a,file)}catch(e:Exception){null}}}
 Dialog(onDismissRequest=onCancel){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)
   .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(26.dp)).padding(22.dp)
   .verticalScroll(rememberScrollState())){
   Row(verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Filled.VerifiedUser,"Safety check",tint=Green,modifier=Modifier.size(26.dp))
    Text("  Safety check",color=Ink,fontSize=19.sp,fontWeight=FontWeight.Bold)}
   Text("${a.name} ${a.versionName} is downloaded. Check the result before installing.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=8.dp))
   val sf=safety
   if(sf==null)Row(verticalAlignment=Alignment.CenterVertically){
    CircularProgressIndicator(color=Accent,modifier=Modifier.size(20.dp))
    Text("  Checking file size, SHA-256 and signature…",color=Dim,fontSize=13.sp)}
   else{
    val passed=sf.sizeOk&&(sf.shaOk!=false)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
     .background(if(passed)Color(0xFF0E2A18) else Color(0xFF2A1214)).padding(12.dp),
     verticalAlignment=Alignment.CenterVertically){
     Icon(if(passed)Icons.Filled.CheckCircle else Icons.Filled.Warning,"Result",
      tint=if(passed)Green else Color(0xFFFF453A),modifier=Modifier.size(22.dp))
     Text(if(passed)"  Check passed" else "  Check did not pass — do not install",
      color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)}
    Spacer(Modifier.height(12.dp))
    SafetyLine("File",sf.fileName)
    SafetyLine("Size","${fmtSize(sf.actualSize)} (${sf.actualSize} bytes) — expected ${sf.expectedSize} bytes: "+
     if(sf.sizeOk)"match" else "MISMATCH")
    SafetyLine("SHA-256 (file)",sf.shaActual)
    SafetyLine("SHA-256 (catalog)",sf.shaExpected?:"Not listed in catalog")
    SafetyLine("SHA-256 result",when(sf.shaOk){true->"Match";false->"MISMATCH"
     else->"Cannot verify — no hash in catalog"})
    SafetyLine("Package in file",sf.pkg)
    SafetyLine("Version in file",sf.version)
    SafetyLine("Signing certificate SHA-256",sf.signer)
    Text("Android will still show its own install confirmation. If the package or version above is not what you expected, cancel.",
     color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}
   Spacer(Modifier.height(16.dp))
   Row{
    OutlinedButton(onClick=onCancel,shape=RoundedCornerShape(18.dp)){
     Text("Cancel",color=Ink)}
    Spacer(Modifier.width(10.dp))
    Button(onClick=onInstall,enabled=safety!=null,
     colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
     shape=RoundedCornerShape(18.dp)){
     Text("Install",fontWeight=FontWeight.SemiBold)}}}}}

@Composable fun SafetyLine(label:String,value:String){
 Column(Modifier.padding(vertical=4.dp)){
  Text(label,color=Dim,fontSize=11.sp)
  Text(value,color=Ink,fontSize=13.sp)}}

@Composable fun PublishField(label:String,value:String,onValue:(String)->Unit,
 hint:String="",singleLine:Boolean=true){
 Column(Modifier.padding(vertical=5.dp)){
  Text(label,color=Ink,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
  if(hint.isNotBlank())Text(hint,color=Dim,fontSize=11.sp)
  OutlinedTextField(value=value,onValueChange=onValue,singleLine=singleLine,
   modifier=Modifier.fillMaxWidth(),
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
    focusedBorderColor=Accent,unfocusedBorderColor=Color(0x33FFFFFF)))}}

@Composable fun PublishScreen(onBack:()->Unit){
 val ctx=LocalContext.current
 var name by remember{mutableStateOf("")};var id by remember{mutableStateOf("")}
 var dev by remember{mutableStateOf("Gyan")};var cat by remember{mutableStateOf("Tools")}
 var sub by remember{mutableStateOf("")};var about by remember{mutableStateOf("")}
 var whatsNew by remember{mutableStateOf("")};var pkg by remember{mutableStateOf("")}
 var versionName by remember{mutableStateOf("1.0.0")}
 var versionCode by remember{mutableStateOf("1")}
 var sizeBytes by remember{mutableStateOf("")}
 var downloadUrl by remember{mutableStateOf("")}
 var archive by remember{mutableStateOf("apk")}
 var sha by remember{mutableStateOf("")};var bannerUrl by remember{mutableStateOf("")}
 var shots by remember{mutableStateOf("")};var featured by remember{mutableStateOf(false)}
 var videoUrl by remember{mutableStateOf("")};var devVerified by remember{mutableStateOf(false)}
 var generated by remember{mutableStateOf("")}
 var error by remember{mutableStateOf("")}
 fun generate(){
  error=""
  val missing=mutableListOf<String>()
  if(name.isBlank())missing+="App name";if(id.isBlank())missing+="App id"
  if(sub.isBlank())missing+="Short line";if(about.isBlank())missing+="About"
  if(pkg.isBlank())missing+="Package name"
  if(versionCode.toIntOrNull()==null)missing+="Version code (number)"
  if(sizeBytes.toLongOrNull()==null)missing+="Size in bytes (number)"
  if(!downloadUrl.startsWith("https://"))missing+="Download URL (https)"
  if(missing.isNotEmpty()){error="Fill these first: "+missing.joinToString(", ")
   generated="";return}
  val o=JSONObject()
  o.put("id",id.trim().lowercase());o.put("name",name.trim());o.put("dev",dev.trim())
  o.put("cat",cat.trim());o.put("sub",sub.trim());o.put("about",about.trim())
  o.put("whatsNew",whatsNew.trim());o.put("package",pkg.trim())
  o.put("versionName",versionName.trim());o.put("versionCode",versionCode.toInt())
  o.put("sizeBytes",sizeBytes.toLong());o.put("downloadUrl",downloadUrl.trim())
  o.put("archive",archive.trim().ifBlank{"apk"})
  if(sha.isBlank())o.put("sha256",JSONObject.NULL) else o.put("sha256",sha.trim().lowercase())
  if(featured)o.put("featured",true)
  o.put("bannerUrl",bannerUrl.trim())
  val sa=JSONArray();shots.split(",").map{it.trim()}.filter{it.isNotBlank()}
   .forEach{sa.put(it)};o.put("screenshots",sa)
  o.put("rating",JSONObject.NULL);o.put("downloads",0)
  o.put("devVerified",devVerified)
  if(videoUrl.isBlank())o.put("videoUrl",JSONObject.NULL) else o.put("videoUrl",videoUrl.trim())
  val h=JSONArray();val ho=JSONObject();ho.put("version",versionName.trim())
  ho.put("date",SimpleDateFormat("yyyy-MM-dd",Locale.ENGLISH).format(Date()))
  ho.put("notes",whatsNew.trim());h.put(ho);o.put("history",h)
  generated=o.toString(1)}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=60.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Column{Text("Developer publish panel",color=Ink,fontSize=19.sp,fontWeight=FontWeight.Bold)
     Text("Make a catalog entry. No login, no token, nothing stored.",
      color=Dim,fontSize=12.sp)}}
   Column(Modifier.padding(horizontal=20.dp)){
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp)){
     Text("How publishing works",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
     Text("1. Upload the APK to a GitHub Release and copy its download link.\n"+
      "2. Fill this form and tap Generate catalog entry.\n"+
      "3. Copy the JSON and paste it into the \"apps\" list in catalog.json in the Rout-Pro/r2-store repo on GitHub (for an update, replace that app's old entry and raise versionCode).\n"+
      "4. Commit on GitHub. R2 Store picks it up on the next catalog check; no store update is needed.\n"+
      "This panel never asks for or stores a GitHub password or token. Publishing happens only when you commit on GitHub yourself.",
      color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))}
    Spacer(Modifier.height(10.dp))
    PublishField("App name",name,{name=it})
    PublishField("App id",id,{id=it},"Short lowercase id, for example myapp")
    PublishField("Developer",dev,{dev=it})
    PublishField("Category",cat,{cat=it},"AI, Tools, Entertainment or Create")
    PublishField("Short line",sub,{sub=it},"One line shown under the app name")
    PublishField("About",about,{about=it},"",singleLine=false)
    PublishField("What's new",whatsNew,{whatsNew=it},"",singleLine=false)
    PublishField("Package name",pkg,{pkg=it},"For example com.gyan.myapp")
    Row{Box(Modifier.weight(1f)){PublishField("Version name",versionName,{versionName=it})}
     Spacer(Modifier.width(12.dp))
     Box(Modifier.weight(1f)){PublishField("Version code",versionCode,{versionCode=it},
      "Must rise on every update")}}
    PublishField("Size in bytes",sizeBytes,{sizeBytes=it},"Exact APK file size")
    PublishField("Download URL",downloadUrl,{downloadUrl=it},"Direct https link to the APK or zip")
    PublishField("Archive type",archive,{archive=it},"apk, or zip if the link is a zip containing an APK")
    PublishField("SHA-256",sha,{sha=it},"Optional but recommended; used by the safety check")
    PublishField("Banner image URL",bannerUrl,{bannerUrl=it})
    PublishField("Screenshot URLs",shots,{shots=it},"Comma-separated https image links",singleLine=false)
    PublishField("Video preview URL",videoUrl,{videoUrl=it},
     "Optional direct https MP4 link; leave empty for no video preview")
    Row(verticalAlignment=Alignment.CenterVertically){
     Checkbox(checked=featured,onCheckedChange={featured=it},
      colors=CheckboxDefaults.colors(checkedColor=Accent))
     Text("Featured app on Home",color=Ink,fontSize=14.sp)}
    Row(verticalAlignment=Alignment.CenterVertically){
     Checkbox(checked=devVerified,onCheckedChange={devVerified=it},
      colors=CheckboxDefaults.colors(checkedColor=Accent))
     Text("Verified developer (published by store owner)",color=Ink,fontSize=14.sp)}
    if(error.isNotBlank())Text(error,color=Color(0xFFFF453A),fontSize=13.sp,
     modifier=Modifier.padding(vertical=6.dp))
    Button(onClick={generate()},modifier=Modifier.fillMaxWidth().pressScale(),
     colors=ButtonDefaults.buttonColors(containerColor=Accent,contentColor=Color.Black),
     shape=RoundedCornerShape(20.dp)){
     Text("Generate catalog entry",fontWeight=FontWeight.SemiBold)}
    if(generated.isNotBlank()){
     Spacer(Modifier.height(14.dp))
     Text("Catalog entry JSON",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
     Text("Paste this inside the \"apps\" list in catalog.json (Rout-Pro/r2-store).",
      color=Dim,fontSize=12.sp)
     Box(Modifier.fillMaxWidth().padding(top=8.dp).clip(RoundedCornerShape(18.dp))
      .background(Card).padding(14.dp)){
      Text(generated,color=Ink,fontSize=12.sp)}
     Spacer(Modifier.height(12.dp))
     Row{
      Button(onClick={val cm=ctx.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("R2 Store catalog entry",generated))
        Toast.makeText(ctx,"Catalog entry copied",Toast.LENGTH_SHORT).show()},
       colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
       shape=RoundedCornerShape(18.dp)){Text("Copy JSON",fontWeight=FontWeight.SemiBold)}
      Spacer(Modifier.width(10.dp))
      OutlinedButton(onClick={ctx.startActivity(Intent.createChooser(
         Intent(Intent.ACTION_SEND).setType("text/plain")
          .putExtra(Intent.EXTRA_TEXT,generated),"Share catalog entry"))},
       shape=RoundedCornerShape(18.dp)){Text("Share JSON",color=Ink)}}}}}}}

// ---- v1.4.0 additions ----
@Composable fun StoreUpdateBanner(storeVn:String,selfDl:Dl,onSelfUpdate:()->Unit){
 Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(22.dp)).background(Color(0xFF0E2A18))
  .border(1.dp,Color(0x5530D158),RoundedCornerShape(22.dp)).padding(16.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.SystemUpdate,"Store update",tint=Green,modifier=Modifier.size(24.dp))
   Column(Modifier.weight(1f).padding(start=10.dp)){
    Text("R2 Store $storeVn is available",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    Text("You are on v$STORE_VN. The update downloads from the official R2 Store link and goes through the same safety check before install.",
     color=Dim,fontSize=12.sp)}}
  Spacer(Modifier.height(10.dp))
  val label=when(selfDl){is Dl.Running->"Downloading ${selfDl.pct}%"
   is Dl.Queued->"Queued #${selfDl.pos}";is Dl.Done->"Install update"
   is Dl.Failed->"Retry update";else->"Update R2 Store"}
  Button(onClick=onSelfUpdate,modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Green,contentColor=Color.Black),
   shape=RoundedCornerShape(18.dp)){
   Text(label,fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
  if(selfDl is Dl.Failed)Text(selfDl.msg,color=Color(0xFFFF453A),fontSize=12.sp,
   modifier=Modifier.padding(top=6.dp))}}

@Composable fun DownloadSettingsCard(wifiOnly:Boolean,onWifiOnly:(Boolean)->Unit){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text("Wi-Fi only downloads",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
    Text("When on, app downloads and updates are blocked on mobile data and only run on Wi-Fi, so your mobile data is not used. Saved on this device.",
     color=Dim,fontSize=13.sp)}
   Switch(checked=wifiOnly,onCheckedChange=onWifiOnly,
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,checkedTrackColor=Green))}}}

@Composable fun PinField(label:String,value:String,onValue:(String)->Unit){
 OutlinedTextField(value=value,onValueChange={onValue(it.filter{c->c.isDigit()}.take(6))},
  label={Text(label,color=Dim)},singleLine=true,
  visualTransformation=PasswordVisualTransformation(),
  keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),
  modifier=Modifier.fillMaxWidth().padding(vertical=5.dp),
  colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
   focusedBorderColor=Accent,unfocusedBorderColor=Color(0x33FFFFFF)))}

@Composable fun ParentalPinCard(pinEnabled:Boolean,onPinEnabled:(Boolean)->Unit){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var current by remember{mutableStateOf("")}
 var newPin by remember{mutableStateOf("")}
 var confirm by remember{mutableStateOf("")}
 var msg by remember{mutableStateOf("")}
 fun verify(pin:String):Boolean{
  val salt=prefs.getString("pinSalt","")?:""
  val hash=prefs.getString("pinHash","")?:""
  return salt.isNotBlank()&&hash.isNotBlank()&&pinHash(salt,pin)==hash}
 fun savePin(pin:String){
  val salt=UUID.randomUUID().toString()
  prefs.edit().putString("pinSalt",salt).putString("pinHash",pinHash(salt,pin))
   .putBoolean("pinEnabled",true).apply();onPinEnabled(true)}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Lock,"Parental PIN",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Parental PIN lock for installs",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text(if(pinEnabled)"ON: the PIN is required before every install from R2 Store. The PIN is stored only on this phone as a salted hash, never in plain text. This is a local lock only; it does not protect other installers or phone settings."
   else "OFF: set a 4-6 digit PIN and R2 Store will ask for it before every install. The PIN is stored only on this phone as a salted hash, never in plain text. This is a local lock only; it does not protect other installers or phone settings.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  if(pinEnabled)PinField("Current PIN",current,{current=it})
  PinField(if(pinEnabled)"New PIN (4-6 digits)" else "Set PIN (4-6 digits)",newPin,{newPin=it})
  PinField("Confirm PIN",confirm,{confirm=it})
  if(msg.isNotBlank())Text(msg,color=Color(0xFFFF9F0A),fontSize=13.sp,
   modifier=Modifier.padding(vertical=4.dp))
  Row(Modifier.padding(top=8.dp)){
   Button(onClick={
     when{
      pinEnabled&&!verify(current)->msg="Wrong current PIN. PIN not changed."
      newPin.length<4->msg="PIN must be 4 to 6 digits."
      newPin!=confirm->msg="PIN and confirm PIN do not match."
      else->{savePin(newPin);current="";newPin="";confirm=""
       msg="Parental PIN saved. It will be asked before every install."
       Toast.makeText(ctx,"Parental PIN saved",Toast.LENGTH_SHORT).show()}}},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
    shape=RoundedCornerShape(18.dp)){
    Text(if(pinEnabled)"Change PIN" else "Set PIN",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   if(pinEnabled){Spacer(Modifier.width(10.dp))
    OutlinedButton(onClick={
      if(verify(current)){
       prefs.edit().remove("pinSalt").remove("pinHash")
        .putBoolean("pinEnabled",false).apply();onPinEnabled(false)
       current="";newPin="";confirm="";msg="Parental PIN removed."
       Toast.makeText(ctx,"Parental PIN removed",Toast.LENGTH_SHORT).show()}
      else msg="Wrong current PIN. PIN not removed."},
     shape=RoundedCornerShape(18.dp)){Text("Remove PIN",color=Ink)}}}}}

@Composable fun PinPromptDialog(onCancel:()->Unit,onOk:()->Unit){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var pin by remember{mutableStateOf("")}
 var error by remember{mutableStateOf("")}
 Dialog(onDismissRequest=onCancel){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)
   .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(26.dp)).padding(22.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Filled.Lock,"PIN required",tint=Accent,modifier=Modifier.size(24.dp))
    Text("  Parental PIN required",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)}
   Text("Enter the parental PIN to install this app.",color=Dim,fontSize=13.sp,
    modifier=Modifier.padding(vertical=8.dp))
   PinField("PIN",pin,{pin=it;error=""})
   if(error.isNotBlank())Text(error,color=Color(0xFFFF453A),fontSize=13.sp)
   Spacer(Modifier.height(12.dp))
   Row{
    OutlinedButton(onClick=onCancel,shape=RoundedCornerShape(18.dp)){
     Text("Cancel",color=Ink)}
    Spacer(Modifier.width(10.dp))
    Button(onClick={
      val salt=prefs.getString("pinSalt","")?:""
      val hash=prefs.getString("pinHash","")?:""
      if(salt.isNotBlank()&&pinHash(salt,pin)==hash)onOk()
      else{error="Wrong PIN. Install blocked.";pin=""}},
     colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
     shape=RoundedCornerShape(18.dp)){
     Text("Unlock & install",fontWeight=FontWeight.SemiBold)}}}}}

@Composable fun NotificationsCard(){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Text("New app & update notifications",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
  Text("R2 Store checks the catalog about every 12 hours on this phone and notifies you when a new app is added, an app gets a new version, or R2 Store itself has an update. This works locally with no server.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Text("Instant server push (Firebase Cloud Messaging): NOT CONFIGURED. No Firebase project or push server exists yet, so notifications can arrive up to about 12 hours after a release, not instantly.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))}}

@Composable fun CopySqlButton(label:String,sql:String){
 val ctx=LocalContext.current
 OutlinedButton(onClick={
   val cm=ctx.getSystemService(ClipboardManager::class.java)
   cm.setPrimaryClip(ClipData.newPlainText(label,sql))
   Toast.makeText(ctx,"$label copied. Paste it in the Supabase SQL editor.",
    Toast.LENGTH_LONG).show()},
  shape=RoundedCornerShape(18.dp)){
  Icon(Icons.Filled.ContentCopy,label,tint=Ink,modifier=Modifier.size(16.dp))
  Text("  $label",color=Ink,fontSize=13.sp)}}

@Composable fun SupabaseSetupCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 val scope=rememberCoroutineScope()
 var url by remember{mutableStateOf(prefs.getString("supabaseUrl","")?:"")}
 var key by remember{mutableStateOf(prefs.getString("supabaseAnonKey","")?:"")}
 var status by remember{mutableStateOf(
  if(supabaseReady())"Configured in this app. Ratings, reviews and download counts sync to your Supabase project."
  else "NOT CONFIGURED. Ratings, reviews and download counts stay on this device only.")}
 var testing by remember{mutableStateOf(false)}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Cloud,"Supabase backend",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Supabase backend setup",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text(status,color=if(supabaseReady())Green else Color(0xFFFF9F0A),fontSize=13.sp,
   modifier=Modifier.padding(top=6.dp))
  Text("Make ratings, reviews and download counts real and shared, using your own free Supabase project. Do this once, in your own account:\n"+
   "1. Go to supabase.com and create a free account, then create a new project (pick any name and a strong database password; keep that password private).\n"+
   "2. In the project, open SQL Editor, tap Copy tables SQL below, paste it there and run it. This creates the ratings and downloads tables and the app_aggregates view.\n"+
   "3. Tap Copy RLS SQL below, paste it in the SQL Editor and run it. This turns on Row Level Security and lets the app insert and read ratings/downloads with the anon key only.\n"+
   "4. Open Project Settings, then API. Copy the Project URL and the publishable anon key.\n"+
   "5. Paste both below, tap Save, then tap Test connection. After that, ratings and downloads from this app sync to your project, and server totals show on each app page.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))
  Spacer(Modifier.height(10.dp))
  Row{CopySqlButton("Copy tables SQL",SUPABASE_TABLES_SQL)
   Spacer(Modifier.width(10.dp));CopySqlButton("Copy RLS SQL",SUPABASE_RLS_SQL)}
  Spacer(Modifier.height(12.dp))
  Text("Enter these IN THIS APP ONLY. They are saved on this phone only, never in the repo, catalog or APK, and you should never send them in chat.",
   color=Dim,fontSize=12.sp)
  OutlinedTextField(value=url,onValueChange={url=it.trim()},singleLine=true,
   label={Text("Supabase project URL",color=Dim)},
   placeholder={Text("https://your-project.supabase.co",color=Dim)},
   modifier=Modifier.fillMaxWidth().padding(vertical=5.dp),
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
    focusedBorderColor=Accent,unfocusedBorderColor=Color(0x33FFFFFF)))
  OutlinedTextField(value=key,onValueChange={key=it.trim()},singleLine=true,
   label={Text("Publishable anon key",color=Dim)},
   visualTransformation=PasswordVisualTransformation(),
   modifier=Modifier.fillMaxWidth().padding(vertical=5.dp),
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
    focusedBorderColor=Accent,unfocusedBorderColor=Color(0x33FFFFFF)))
  Text("WARNING: paste only the publishable anon key. NEVER paste the service_role key anywhere in this app: it bypasses all security rules and must stay secret in your Supabase dashboard.",
   color=Color(0xFFFF453A),fontSize=12.sp,modifier=Modifier.padding(vertical=4.dp))
  Row(Modifier.padding(top=8.dp)){
   Button(onClick={
     when{
      !url.startsWith("https://")||!url.contains("supabase")->
       status="Enter a valid Supabase project URL, like https://your-project.supabase.co"
      key.isBlank()->status="Paste the publishable anon key first."
      key.contains("service_role",true)->
       status="That looks like a service_role key. Never paste it here. Use the publishable anon key only."
      else->{supabaseUrl=url.trimEnd('/');supabaseAnonKey=key
       prefs.edit().putString("supabaseUrl",supabaseUrl)
        .putString("supabaseAnonKey",key).apply()
       status="Saved on this phone. Tap Test connection to verify."
       Toast.makeText(ctx,"Supabase settings saved on this device",
        Toast.LENGTH_SHORT).show()}}},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
    shape=RoundedCornerShape(18.dp)){
    Text("Save",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   Spacer(Modifier.width(10.dp))
   OutlinedButton(onClick={
     if(testing)return@OutlinedButton;testing=true;status="Testing connection…"
     scope.launch(Dispatchers.IO){val r=supabaseTest()
      withContext(Dispatchers.Main){status=r;testing=false}}},
    shape=RoundedCornerShape(18.dp)){
    Text(if(testing)"Testing…" else "Test connection",color=Ink,fontSize=13.sp)}
   Spacer(Modifier.width(10.dp))
   TextButton(onClick={supabaseUrl="";supabaseAnonKey="";url="";key=""
     prefs.edit().remove("supabaseUrl").remove("supabaseAnonKey").apply()
     status="NOT CONFIGURED. Ratings, reviews and download counts stay on this device only."}){
    Text("Clear",color=Color(0xFFFF453A),fontSize=13.sp)}}}}

@Composable fun CompareScreen(apps:List<StoreApp>,onBack:()->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,
 localCounts:Map<String,Int>){
 var aId by remember{mutableStateOf(apps.getOrNull(0)?.id?:"")}
 var bId by remember{mutableStateOf(apps.getOrNull(1)?.id?:"")}
 val a=apps.firstOrNull{it.id==aId}; val b=apps.firstOrNull{it.id==bId}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=60.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Column{Text("Compare apps",color=Ink,fontSize=19.sp,fontWeight=FontWeight.Bold)
     Text("Pick two apps and see them side by side.",color=Dim,fontSize=12.sp)}}
   Text("First app",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(apps){app->Chip((if(app.id==aId)"● " else "")+app.name){aId=app.id}}}
   Text("Second app",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(apps){app->Chip((if(app.id==bId)"● " else "")+app.name){bId=app.id}}}
   Spacer(Modifier.height(14.dp))}
  if(a!=null&&b!=null)item{
   if(a.id==b.id)Text("Pick two different apps to compare.",color=Color(0xFFFF9F0A),
    fontSize=14.sp,modifier=Modifier.padding(horizontal=20.dp))
   Row(Modifier.padding(horizontal=20.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
    listOf(a,b).forEach{app->
     Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Card)
      .border(1.dp,Color(0x14FFFFFF),RoundedCornerShape(22.dp)).padding(16.dp)){
      AppIcon(app,56);Spacer(Modifier.height(10.dp))
      Row(verticalAlignment=Alignment.CenterVertically){
       Text(app.name,color=Ink,fontWeight=FontWeight.Bold,fontSize=17.sp)
       if(app.devVerified){Spacer(Modifier.width(5.dp));VerifiedBadge(compact=true)}}
      Text(app.sub,color=Dim,fontSize=12.sp)
      Spacer(Modifier.height(10.dp))
      CompareLine("Version",app.versionName)
      CompareLine("Size",fmtSize(app.sizeBytes))
      CompareLine("Category",app.cat)
      CompareLine("Rating",ratingText(app))
      CompareLine("Downloads",downloadsText(app,localCounts[app.id]?:0))
      CompareLine("Status",when{installed(app)<0->"Not installed"
       installed(app)<app.versionCode->"Update available";else->"Installed"})
      Spacer(Modifier.height(10.dp))
      ActionButton(app,installed(app),downloads[app.id]?:Dl.Idle){onAction(app)}
      Spacer(Modifier.height(8.dp))
      OutlinedButton(onClick={onOpen(app)},shape=RoundedCornerShape(18.dp)){
       Text("Details",color=Ink,fontSize=13.sp)}}}}
   Column(Modifier.padding(horizontal=20.dp,vertical=12.dp)){
    Text("What's new",color=Ink,fontWeight=FontWeight.Bold,fontSize=16.sp)
    Text(a.name+": "+a.whatsNew,color=Dim,fontSize=13.sp,
     modifier=Modifier.padding(top=6.dp))
    Text(b.name+": "+b.whatsNew,color=Dim,fontSize=13.sp,
     modifier=Modifier.padding(top=6.dp))
    Text("Ratings show ★ New until real ratings exist. Downloads = catalog starting value + downloads on this device; server totals appear only when Supabase is configured in Profile. Nothing here is faked.",
     color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=10.dp))}}}}

@Composable fun CompareLine(label:String,value:String){
 Column(Modifier.padding(vertical=3.dp)){
  Text(label,color=Dim,fontSize=11.sp)
  Text(value,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}
