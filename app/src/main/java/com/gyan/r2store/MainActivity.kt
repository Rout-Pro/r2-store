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
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.app.usage.StorageStatsManager
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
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
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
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
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

const val CATALOG_URL="https://raw.githubusercontent.com/Rout-Pro/r2-store/main/catalog.json"
const val STORE_LINK="https://github.com/Rout-Pro/r2-store/releases/download/store/R2Store-arm64.apk"
const val STORE_VC=22
const val STORE_VN="3.1.0"

data class Hist(val version:String,val date:String,val notes:String)
data class StoreApp(val id:String,val name:String,val dev:String,val cat:String,val sub:String,
 val about:String,val whatsNew:String,val pkg:String,val versionName:String,val versionCode:Int,
 val sizeBytes:Long,val url:String,val archive:String,val sha:String?,val featured:Boolean,
 val banner:String,val shots:List<String>,val rating:Double?,val downloads:Long,val history:List<Hist>,
 val devVerified:Boolean=false,val videoUrl:String="",val shotsNote:String="",
 val permissions:List<String> = emptyList(),
 val betaVersionName:String="",val betaVersionCode:Int=0,val betaUrl:String="",
 val betaSizeBytes:Long=0,val betaSha:String?=null,val betaNotes:String="",
 val price:String="Free",val free:Boolean=true,
 val ageRating:String="Everyone",val dsCollected:String="",
 val dsShared:String="",val dsNote:String="",
 val languages:List<String> = emptyList(),val minSdk:Int=0,
 val archs:List<String> = emptyList(),
 val tags:List<String> = emptyList(),
 val supportUrl:String="")

sealed interface Dl { object Idle:Dl; data class Queued(val pos:Int):Dl
 data class Running(val pct:Int,val paused:Boolean=false,val speedBps:Long=0,val etaSec:Long=-1,
  val resumedFrom:Long=0):Dl
 data class Done(val file:File):Dl; data class Failed(val msg:String):Dl }

val highContrastState=mutableStateOf(false)
val largeTextState=mutableStateOf(false)
val Bg:Color get()=if(lightThemeState.value)Color(0xFFF2F2F7) else Color(0xFF000000)
val Card:Color get()=when{lightThemeState.value->Color(0xFFFFFFFF)
 highContrastState.value->Color(0xFF1B1B22);else->Color(0xFF101016)}
val Card2:Color get()=when{lightThemeState.value->Color(0xFFE9E9F0)
 highContrastState.value->Color(0xFF26262F);else->Color(0xFF1A1A21)}
val Ink:Color get()=when{lightThemeState.value->Color(0xFF111116)
 highContrastState.value->Color(0xFFFFFFFF);else->Color(0xFFF5F5F7)}
val OnInk:Color get()=if(lightThemeState.value)Color(0xFFFFFFFF) else Color(0xFF000000)
val Dim:Color get()=when{lightThemeState.value->Color(0xFF5A5A66)
 highContrastState.value->Color(0xFFD8D8E2);else->Color(0xFF9A9AA3)}
// Dark values mirror the light alphas in white. (Was `else Line` /
 // `else LineStrong`: infinite recursion = crash in dark theme.)
val Line:Color get()=if(lightThemeState.value)Color(0x14000000) else Color(0x14FFFFFF)
val LineStrong:Color get()=if(lightThemeState.value)Color(0x24000000) else Color(0x24FFFFFF)
val R2Red=Color(0xFFFF2A2A)
val accentState=mutableStateOf(Color(0xFFFF2A2A))
val Accent:Color get()=accentState.value
val ACCENTS=listOf("Red" to Color(0xFFFF2A2A),"Blue" to Color(0xFF0A84FF),"Purple" to Color(0xFFBF5AF2),
 "Green" to Color(0xFF30D158),"Orange" to Color(0xFFFF9F0A),
 "Pink" to Color(0xFFFF375F),"Teal" to Color(0xFF64D2FF))
val Green=Color(0xFF30D158)
// Heavy frosted glass: fully opaque so text behind the dock / floating
// bars is never visible or readable (no ghosting), in every theme.
val Glass:Color get()=when{lightThemeState.value->Color(0xFFFFFFFF)
 highContrastState.value->Color(0xFF0A0A0E);else->Color(0xFF17171E)}
val DockGlass:Brush get()=Brush.verticalGradient(
 if(lightThemeState.value)listOf(Color(0xFFFFFFFF),Color(0xFFF0F0F5))
 else listOf(Color(0xFF23232C),Color(0xFF111116)))
val profileNameState=mutableStateOf("Gyan")
val batterySaverState=mutableStateOf(false)
val betaChannelState=mutableStateOf(false)
val iconPackState=mutableStateOf("Glass")
val favDevState=mutableStateOf(false)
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
 c.setRequestProperty("User-Agent","R2Store/1.6")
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
  c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("User-Agent","R2Store/1.6")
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
  c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","R2Store/1.6")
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
  catalogStoreUrl=root.optString("storeDownloadUrl").ifBlank{STORE_LINK}
  catalogSupportUrl=root.optString("supportUrl")
   .ifBlank{"https://github.com/Rout-Pro/r2-store/issues"}}catch(e:Exception){}
 try{val b=JSONObject(json).optJSONObject("backend")
  backendCfg=if(b==null)BackendCfg() else BackendCfg(b.optBoolean("enabled",false),
   b.optString("baseUrl"),b.optString("note"))}catch(e:Exception){backendCfg=BackendCfg()}
 try{val an=JSONObject(json).optJSONObject("announcement")
  announcementTitle=an?.optString("title")?:""
  announcementBody=an?.optString("body")?:""
  announcementAppId=an?.optString("appId")?:""
 }catch(e:Exception){announcementTitle="";announcementBody="";announcementAppId=""}
 val arr=JSONObject(json).getJSONArray("apps"); val out=mutableListOf<StoreApp>()
 for(i in 0 until arr.length()){try{val o=arr.getJSONObject(i)
  val rawId=o.getString("id")
  if(!rawId.matches(Regex("[A-Za-z0-9_-]{1,64}")))continue
  val shots=mutableListOf<String>(); val sa=o.optJSONArray("screenshots")
  if(sa!=null)for(j in 0 until sa.length())shots+=sa.optString(j)
  val hist=mutableListOf<Hist>(); val ha=o.optJSONArray("history")
  if(ha!=null)for(j in 0 until ha.length()){val h=ha.getJSONObject(j)
   hist+=Hist(h.optString("version"),h.optString("date"),h.optString("notes"))}
  val beta=if(o.isNull("beta"))null else o.optJSONObject("beta")
  val ds=if(o.isNull("dataSafety"))null else o.optJSONObject("dataSafety")
  val perms=mutableListOf<String>(); val pa=o.optJSONArray("permissions")
  if(pa!=null)for(j in 0 until pa.length())perms+=pa.optString(j)
  val langs=mutableListOf<String>(); val la=o.optJSONArray("languages")
  if(la!=null)for(j in 0 until la.length())langs+=la.optString(j)
  val archs=mutableListOf<String>(); val aa=o.optJSONArray("architectures")
  if(aa!=null)for(j in 0 until aa.length())archs+=aa.optString(j)
  val tags=mutableListOf<String>(); val ta=o.optJSONArray("tags")
  if(ta!=null)for(j in 0 until ta.length())tags+=ta.optString(j)
  out+=StoreApp(o.getString("id"),o.getString("name"),o.optString("dev","Gyan"),o.getString("cat"),
   o.getString("sub"),o.getString("about"),o.optString("whatsNew"),o.getString("package"),
   o.getString("versionName"),o.getInt("versionCode"),o.getLong("sizeBytes"),o.getString("downloadUrl"),
   o.optString("archive","apk"),o.optString("sha256").ifBlank{null},o.optBoolean("featured"),
   o.optString("bannerUrl"),shots,
   if(o.isNull("rating"))null else o.optDouble("rating").takeIf{it>0},
   o.optLong("downloads",0),hist,o.optBoolean("devVerified",false),
   if(o.isNull("videoUrl"))"" else o.optString("videoUrl"),o.optString("shotsNote"),perms,
   beta?.optString("versionName")?:"",beta?.optInt("versionCode",0)?:0,
   beta?.optString("downloadUrl")?:"",beta?.optLong("sizeBytes",0)?:0,
   beta?.optString("sha256")?.ifBlank{null},beta?.optString("notes")?:"",
   o.optString("price","Free").ifBlank{"Free"},
   o.optBoolean("free",o.optString("price","Free").equals("Free",true)),
   o.optString("ageRating","Everyone").ifBlank{"Everyone"},
   ds?.optString("collected")?:"",ds?.optString("shared")?:"",
   ds?.optString("note")?:"",langs,o.optInt("minSdk",0),archs,tags,o.optString("supportUrl"))
  }catch(e:Exception){/* skip one malformed catalog entry, keep the rest */}}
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

fun permissionLabel(p:String):String{
 val k=p.substringAfterLast('.').uppercase()
 return when(k){
  "INTERNET"->"Network: Internet access"
  "ACCESS_NETWORK_STATE","ACCESS_WIFI_STATE","CHANGE_WIFI_STATE","CHANGE_NETWORK_STATE"->
   "Network: Check or change network/Wi-Fi state"
  "CAMERA"->"Camera: Take photos and video"
  "RECORD_AUDIO"->"Microphone: Record audio"
  "ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION","ACCESS_BACKGROUND_LOCATION"->
   "Location: Use your location"
  "READ_EXTERNAL_STORAGE","WRITE_EXTERNAL_STORAGE","MANAGE_EXTERNAL_STORAGE",
  "READ_MEDIA_IMAGES","READ_MEDIA_VIDEO","READ_MEDIA_AUDIO","READ_MEDIA_VISUAL_USER_SELECTED"->
   "Files & media: Read or save files/photos on this phone"
  "POST_NOTIFICATIONS"->"Notifications: Show notifications"
  "BLUETOOTH","BLUETOOTH_ADMIN","BLUETOOTH_CONNECT","BLUETOOTH_SCAN","BLUETOOTH_ADVERTISE"->
   "Bluetooth: Find and connect to Bluetooth devices"
  "READ_CONTACTS","WRITE_CONTACTS","GET_ACCOUNTS"->"Contacts: Read or change contacts/accounts"
  "SEND_SMS","READ_SMS","RECEIVE_SMS"->"SMS: Send or read text messages"
  "CALL_PHONE","READ_PHONE_STATE","READ_PHONE_NUMBERS"->"Phone: Calls and phone state"
  "REQUEST_INSTALL_PACKAGES","INSTALL_PACKAGES"->"Install apps: Ask Android to install apps"
  "SYSTEM_ALERT_WINDOW"->"Display: Draw over other apps"
  "FOREGROUND_SERVICE","FOREGROUND_SERVICE_MEDIA_PLAYBACK","FOREGROUND_SERVICE_MICROPHONE",
  "FOREGROUND_SERVICE_CONNECTED_DEVICE"->"Background: Run a foreground service"
  "WAKE_LOCK"->"Power: Keep the phone awake while working"
  "VIBRATE"->"Device: Vibrate"
  "QUERY_ALL_PACKAGES"->"Apps: See the list of installed apps"
  "BIND_ACCESSIBILITY_SERVICE"->"Accessibility: Accessibility service (can read screen and act)"
  "BIND_NOTIFICATION_LISTENER_SERVICE"->"Notifications: Read notifications from other apps"
  "SCHEDULE_EXACT_ALARM","USE_EXACT_ALARM"->"Alarms: Schedule exact alarms"
  "RECEIVE_BOOT_COMPLETED"->"Startup: Start after the phone restarts"
  "USE_BIOMETRIC","USE_FINGERPRINT"->"Biometrics: Fingerprint/face unlock"
  "NFC"->"NFC: Near-field communication"
  "FLASHLIGHT"->"Camera: Flashlight"
  "MODIFY_AUDIO_SETTINGS"->"Audio: Change audio settings"
  "READ_CALENDAR","WRITE_CALENDAR"->"Calendar: Read or change calendar"
  "BODY_SENSORS","ACTIVITY_RECOGNITION"->"Health & sensors: Body/activity sensors"
  else->"Other: "+k.lowercase().replace('_',' ').replaceFirstChar{it.uppercase()}}}
fun permissionLines(perms:List<String>):List<String> =
 perms.map{permissionLabel(it)}.distinct().sorted()

fun fetchCatalog():Pair<List<StoreApp>,Int>{
 // Cache-bust: raw.githubusercontent is CDN-cached for minutes, which made
 // a just-published update invisible / mismatched on the phone.
 val c=URL(CATALOG_URL+"?t="+System.currentTimeMillis()).openConnection() as HttpURLConnection
 c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","R2Store/1.6")
 if(c.responseCode!=200)throw Exception("Server ${c.responseCode}")
 val json=c.inputStream.bufferedReader().readText()
 return parseCatalog(json) to JSONObject(json).optInt("storeVersionCode",STORE_VC)}
fun fetchCatalogCached(ctx:Context):Pair<List<StoreApp>,Int>{
 val c=URL(CATALOG_URL+"?t="+System.currentTimeMillis()).openConnection() as HttpURLConnection
 c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","R2Store/1.6")
 if(c.responseCode!=200)throw Exception("Server ${c.responseCode}")
 val json=c.inputStream.bufferedReader().readText()
 val parsed=parseCatalog(json)
 if(parsed.isEmpty())throw Exception("Catalog was empty or invalid")
 try{val tmp=File(ctx.filesDir,"catalog_cache.tmp");tmp.writeText(json)
  val dest=File(ctx.filesDir,"catalog_cache.json");dest.delete();tmp.renameTo(dest)
 }catch(e:Exception){}
 val now=System.currentTimeMillis()
 ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE).edit()
  .putLong("catalogFetchedAt",now).apply()
 catalogFetchedAtState.value=now;catalogSourceState.value="Live catalog from GitHub"
 return parsed to JSONObject(json).optInt("storeVersionCode",STORE_VC)}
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
 val pkg:String,val version:String,val signer:String,
 val permissions:List<String> = emptyList(),val versionCode:Int=0,
 val installedSigner:String="",val signerMismatch:Boolean=false)
fun signerOfPi(pi:android.content.pm.PackageInfo?):String{
 if(pi==null)return ""
 return try{val certs=if(Build.VERSION.SDK_INT>=28)pi.signingInfo?.apkContentsSigners
   else @Suppress("DEPRECATION")pi.signatures
  val first=certs?.firstOrNull()?:return ""
  MessageDigest.getInstance("SHA-256").digest(first.toByteArray())
   .joinToString(":"){"%02X".format(it)}}catch(e:Exception){""}}
// Automatic install gate. Version is compared by versionCode, not by the
// display versionName: catalog names like Iris "v42" never equal the APK
// versionName ("1.0.11400"), which used to fail every Iris install.
// A missing catalog SHA (Agent X zip) does not block; a wrong SHA does.
// For zip downloads the catalog size is the zip size, not the APK inside.
fun safetyPassed(a:StoreApp,sf:Safety):Boolean{
 if(sf.signerMismatch)return false
 // Self-update: the permanent APK is replaced before the catalog fields
 // land, so a catalog size/SHA/version lag must not block a genuine
 // update. Signer continuity with the installed R2 Store + a higher
 // versionCode is the real proof; anything else still blocks.
 if(a.id=="r2store-self"&&sf.pkg=="com.gyan.r2store"&&
   sf.versionCode>STORE_VC&&sf.signer.isNotBlank()&&
   sf.signer!="Not available"&&sf.signer==sf.installedSigner)return true
 val verOk=if(sf.versionCode>0&&a.versionCode>0)sf.versionCode==a.versionCode
  else sf.version.removePrefix("v")==a.versionName.removePrefix("v")
 return sf.sizeOk&&sf.shaOk!=false&&sf.pkg==a.pkg&&verOk}
fun safetyCheck(ctx:Context,a:StoreApp,file:File):Safety{
 val md=MessageDigest.getInstance("SHA-256")
 file.inputStream().use{val b=ByteArray(64*1024);while(true){val n=it.read(b);if(n<0)break;md.update(b,0,n)}}
 val hex=md.digest().joinToString(""){"%02x".format(it)}
 var pkg="Unknown";var ver="Unknown";var signer="Not available";var vc=0
 var perms:List<String> = emptyList()
 try{val flags=(if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES
   else @Suppress("DEPRECATION")PackageManager.GET_SIGNATURES) or
   PackageManager.GET_PERMISSIONS
  val pi=ctx.packageManager.getPackageArchiveInfo(file.absolutePath,flags)
  if(pi!=null){pkg=pi.packageName?:"Unknown";ver=pi.versionName?:"Unknown"
   vc=if(Build.VERSION.SDK_INT>=28)pi.longVersionCode.toInt()
    else @Suppress("DEPRECATION")pi.versionCode
   perms=pi.requestedPermissions?.toList()?:emptyList()
   val sg=signerOfPi(pi);if(sg.isNotBlank())signer=sg}}
 catch(e:Exception){}
 var installedSigner=""
 try{val flags=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES
   else @Suppress("DEPRECATION")PackageManager.GET_SIGNATURES
  installedSigner=signerOfPi(ctx.packageManager.getPackageInfo(a.pkg,flags))}
 catch(e:Exception){}
 val mismatch=installedSigner.isNotBlank()&&signer.isNotBlank()&&
  signer!="Not available"&&installedSigner!=signer
 return Safety(file.name,file.length(),a.sizeBytes,hex,a.sha,
  if(a.sha==null)null else hex==a.sha,
  a.archive=="zip"||a.sizeBytes<=0||file.length()==a.sizeBytes,pkg,ver,signer,perms,vc,
  installedSigner,mismatch)}

fun installedVcOf(ctx:Context,pkg:String):Int=try{
 val pi=ctx.packageManager.getPackageInfo(pkg,0)
 if(Build.VERSION.SDK_INT>=28)pi.longVersionCode.toInt() else @Suppress("DEPRECATION")pi.versionCode
}catch(e:Exception){-1}

// Local crash log: written only on this phone, never sent automatically.
// The user can view, share or delete it in Profile.
object CrashLog{
 @Volatile var installed=false
 fun file(ctx:Context)=File(ctx.filesDir,"crash_log.txt")
 fun install(ctx:Context){
  if(installed)return;installed=true
  val appCtx=ctx.applicationContext
  val previous=Thread.getDefaultUncaughtExceptionHandler()
  Thread.setDefaultUncaughtExceptionHandler{thread,error->
   try{val f=file(appCtx)
    if(f.exists()&&f.length()>200_000)f.writeText(
     f.readText().takeLast(100_000))
    val sw=StringWriter();error.printStackTrace(PrintWriter(sw))
    f.appendText("---- Crash "+
     SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ENGLISH).format(Date())+" ----\n"+
     "R2 Store v"+STORE_VN+" (versionCode "+STORE_VC+")\n"+
     "Device: "+Build.MANUFACTURER+" "+Build.MODEL+
     "  Android "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\n"+
     "Thread: "+thread.name+"\n"+sw.toString()+"\n")
   }catch(e:Exception){}
   if(previous!=null)previous.uncaughtException(thread,error)
   else{android.os.Process.killProcess(android.os.Process.myPid())
    kotlin.system.exitProcess(10)}}}
 fun read(ctx:Context):String=try{
  val f=file(ctx);if(f.exists())f.readText() else ""}catch(e:Exception){""}
 fun clear(ctx:Context):Boolean=try{file(ctx).delete()}catch(e:Exception){false}}

// Update notification with what's-new text from the catalog.
fun postUpdateNotification(ctx:Context,updates:List<StoreApp>,
 newApps:List<StoreApp>,storeNew:Boolean,storeVn:String){
 // Per-type notification preferences (Profile, v2.1.0).
 val showStore=storeNew&&notifPrefEnabled(ctx,"notifStore")
 val shownNew=if(notifPrefEnabled(ctx,"notifNewApps"))newApps else emptyList()
 val shownUpdates=if(notifPrefEnabled(ctx,"notifUpdates"))updates else emptyList()
 val showWhatsNew=notifPrefEnabled(ctx,"notifChangelog")
 val lines=mutableListOf<String>()
 if(showStore)lines+="R2 Store $storeVn is available (you are on v$STORE_VN)."
 shownNew.take(3).forEach{lines+="New app: ${it.name} ${it.versionName}"+
  if(showWhatsNew&&it.whatsNew.isNotBlank())" — "+it.whatsNew.take(140) else ""}
 shownUpdates.take(4).forEach{lines+="${it.name} ${it.versionName} update"+
  if(showWhatsNew&&it.whatsNew.isNotBlank())" — What's new: "+it.whatsNew.take(160) else ""}
 val extra=(shownNew.size-3).coerceAtLeast(0)+(shownUpdates.size-4).coerceAtLeast(0)
 if(extra>0)lines+="…and $extra more in R2 Store."
 if(lines.isEmpty())return
 val text=lines.joinToString("\n")
 val nm=ctx.getSystemService(NotificationManager::class.java)
 nm.createNotificationChannel(NotificationChannel("updates","App updates",
  NotificationManager.IMPORTANCE_DEFAULT))
 val intent=Intent(ctx,MainActivity::class.java).putExtra("tab",3)
  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
 val pi=PendingIntent.getActivity(ctx,7,intent,
  PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 val title=when{
  shownUpdates.isNotEmpty()->shownUpdates.size.toString()+" app update(s) available"
  shownNew.isNotEmpty()->"New app in R2 Store"
  else->"R2 Store update available"}
 nm.notify(42,NotificationCompat.Builder(ctx,"updates")
  .setSmallIcon(android.R.drawable.stat_sys_download_done)
  .setContentTitle(title).setContentText(lines.first())
  .setStyle(NotificationCompat.BigTextStyle().bigText(text))
  .setContentIntent(pi).setAutoCancel(true).build())}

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
   updateStoreWidget(applicationContext,updates.size+(if(storeNew)1 else 0))
   updateLauncherBadge(applicationContext,updates.size+(if(storeNew)1 else 0))
   val notifyUpdates=(updates+bumped).distinctBy{it.id}
   // Favourite developer: if Gyan is favourited and new-app alerts for the
   // favourite developer are off, new-app lines are held back (updates and
   // store updates still notify). If alerts are on, they notify as usual.
   val favDev=prefs.getBoolean("favDev_Gyan",false)
   val favNotify=prefs.getBoolean("favDevNotify",true)
   val shownNewApps=if(favDev&&!favNotify)emptyList() else newApps
   if(notifyUpdates.isNotEmpty()||storeNew||shownNewApps.isNotEmpty())
    postUpdateNotification(applicationContext,notifyUpdates,shownNewApps,storeNew,catalogStoreVn)
   // Wishlist update reminder: a wishlisted app got a new version since
   // the last check (installed or not).
   val wishIds=prefs.getStringSet("wishlist",emptySet())?:emptySet()
   val wishBumped=bumped.filter{it.id in wishIds}
   if(wishBumped.isNotEmpty()&&notifPrefEnabled(applicationContext,"notifWishlist"))
    postWishlistNotification(applicationContext,wishBumped)
   Result.success()
  }catch(e:Exception){Result.retry()}}}

val navRequestState=mutableStateOf<Pair<Int,String>?>(null)
val storeUpdateState=mutableStateOf(false)
val topUpdateBadgeState=mutableStateOf(0)
val topWishlistBadgeState=mutableStateOf(0)
class MainActivity:ComponentActivity(){
 override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent)
  val t=(intent.getIntExtra("tab",-1).takeIf{it>=0}
   ?:intent.getStringExtra("tab")?.toIntOrNull()?:0).coerceIn(0,4)
  navRequestState.value=t to (intent.getStringExtra("appId")?:"")}
 override fun onCreate(s:Bundle?){super.onCreate(s)
  CrashLog.install(this)
  val bootPrefs=getSharedPreferences("r2store",Context.MODE_PRIVATE)
  loadV21Prefs(this)
  batterySaverState.value=bootPrefs.getBoolean("batterySaver",false)
  betaChannelState.value=bootPrefs.getBoolean("betaChannel",false)
  iconPackState.value=bootPrefs.getString("iconPack","Glass")?:"Glass"
  highContrastState.value=bootPrefs.getBoolean("highContrast",false)
  perfModeState.value=bootPrefs.getBoolean("perfMode",false)
  applyThemeMode(this,bootPrefs.getString("themeMode","Dark")?:"Dark")
  scheduleUpdateChecks(this,updateIntervalState.value,false)
  if(bootPrefs.getBoolean("nightWifi",false))scheduleNightDownloads(this)
  val startTab=(intent?.getIntExtra("tab",-1)?.takeIf{it>=0}
   ?:intent?.getStringExtra("tab")?.toIntOrNull()?:0).coerceIn(0,4)
  val startAppId=intent?.getStringExtra("appId")?:""
  val startAppsMode=intent?.getStringExtra("appsMode")?:""
  setContent{MaterialTheme(colorScheme=if(lightThemeState.value)
   lightColorScheme(background=Bg,surface=Card,onBackground=Ink,onSurface=Ink)
   else darkColorScheme(background=Bg,surface=Card,onBackground=Ink,onSurface=Ink)){
   val baseDensity=LocalDensity.current
   val density=Density(baseDensity.density,
    baseDensity.fontScale*fontScaleState.value)
   CompositionLocalProvider(LocalDensity provides density){SplashGate{StoreRoot(startTab,startAppId,startAppsMode)}}}}}}

// ---- remote image with memory+disk cache + shimmer placeholder ----
val imgCache=mutableMapOf<String,Bitmap>()
@Composable fun RemoteImage(url:String,modifier:Modifier,contentScale:ContentScale=ContentScale.Crop){
 val ctx=LocalContext.current
 var bmp by remember(url){mutableStateOf(imgCache[url])}
 var imgFailed by remember(url){mutableStateOf(false)}
 LaunchedEffect(url){if(bmp==null&&url.isNotBlank())withContext(Dispatchers.IO){
  try{val f=File(File(ctx.filesDir,"imgs").apply{mkdirs()},
    MessageDigest.getInstance("MD5").digest(url.toByteArray()).joinToString(""){"%02x".format(it)}+".img")
   val cached=if(f.exists()&&f.length() in 1..8_000_000)f.readBytes() else null
   val bytes=cached?:run{
    val c=URL(url).openConnection() as HttpURLConnection;c.connectTimeout=8000;c.readTimeout=12000
    if(c.responseCode!=200)throw Exception("img ${c.responseCode}")
    val data=c.inputStream.use{it.readBytes()}
    if(data.size>8_000_000)throw Exception("image too large")
    val tmp=File(f.parentFile,f.name+".tmp");tmp.writeBytes(data)
    f.delete();tmp.renameTo(f);data}
   val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
   BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
   var sample=1
   while(bounds.outWidth/sample>1080||bounds.outHeight/sample>1080)sample*=2
   val opts=BitmapFactory.Options().apply{inSampleSize=sample}
   val decoded=BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
   if(decoded==null){f.delete();throw Exception("bad image")}
   if(imgCache.size>40)imgCache.clear()
   imgCache[url]=decoded;withContext(Dispatchers.Main){bmp=decoded}
  }catch(e:Exception){withContext(Dispatchers.Main){imgFailed=true}}}}
 if(bmp!=null)Image(bmp!!.asImageBitmap(),null,modifier,contentScale=contentScale)
 else if(animationsOff()||imgFailed){Box(modifier.background(Card2))}
 else{val t=rememberInfiniteTransition(label="sh")
  val x by t.animateFloat(0f,1f,infiniteRepeatable(tween(1100),RepeatMode.Reverse),label="shx")
  Box(modifier.background(Brush.linearGradient(
   listOf(Card,Card2.copy(alpha=0.55f+0.45f*x),Card))))}}

@Composable fun Modifier.pressScale():Modifier=this
// Press feedback comes from Material ripple/state layers; an earlier
// scale modifier never received the press interaction, so it was removed
// instead of pretending to animate.

@Composable fun EnterAnim(index:Int,content:@Composable ()->Unit){
 var shown by remember{mutableStateOf(false)}
 LaunchedEffect(Unit){if(!animationsOff())
  delay((index.coerceAtMost(6)*24).toLong());shown=true}
 val a by animateFloatAsState(if(shown)1f else 0f,
  tween(if(animationsOff())1 else 320,easing=FastOutSlowInEasing),label="enter")
 Box(Modifier.alpha(a).offset(y=((1f-a)*8).dp)){content()}}

@Composable fun StoreRoot(startTab:Int=0,startAppId:String="",startAppsMode:String=""){
 val ctx=LocalContext.current; val scope=rememberCoroutineScope()
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var apps by remember{mutableStateOf<List<StoreApp>>(emptyList())}
 var tab by remember{mutableStateOf(startTab)}; var detail by remember{mutableStateOf<StoreApp?>(null)}
 var query by remember{mutableStateOf("")}; var cat by remember{mutableStateOf("All")}
 var refresh by remember{mutableStateOf(0)}
 var lastChecked by remember{mutableStateOf(prefs.getLong("lastChecked",0L))}
 var checking by remember{mutableStateOf(false)}
 var recents by remember{mutableStateOf(
  (prefs.getString("recents","")?:"").split("\n").filter{it.isNotBlank()})}
 var offline by remember{mutableStateOf(false)}
 var catalogFromCache by remember{mutableStateOf(false)}
 var showPublish by remember{mutableStateOf(false)}
 var showDeveloper by remember{mutableStateOf(false)}
 var showTour by remember{mutableStateOf(!prefs.getBoolean("tourSeen",false))}
 var startAppHandled by remember{mutableStateOf(false)}
 var showCompare by remember{mutableStateOf(false)}
 var wifiOnly by remember{mutableStateOf(prefs.getBoolean("wifiOnly",false))}
 var largeText by remember{mutableStateOf(prefs.getBoolean("largeText",false))}
 var highContrast by remember{mutableStateOf(prefs.getBoolean("highContrast",false))}
 var pinEnabled by remember{mutableStateOf(prefs.getBoolean("pinEnabled",false))}
 var storePinEnabled by remember{mutableStateOf(prefs.getBoolean("storePinEnabled",false))}
 var storeUnlocked by remember{mutableStateOf(!prefs.getBoolean("storePinEnabled",false))}
 var collection by remember{mutableStateOf<String?>(null)}
 var storageWarnFor by remember{mutableStateOf<StoreApp?>(null)}
 var pinPromptFor by remember{mutableStateOf<Pair<StoreApp,File>?>(null)}
 var installStatus by remember{mutableStateOf("")}
 var selfApp by remember{mutableStateOf<StoreApp?>(null)}
 var storeVcSeen by remember{mutableStateOf(STORE_VC)}
 LaunchedEffect(Unit){supabaseUrl=prefs.getString("supabaseUrl","")?:""
  supabaseAnonKey=prefs.getString("supabaseAnonKey","")?:""
  favDevState.value=prefs.getBoolean("favDev_Gyan",false)}
 var qrText by remember{mutableStateOf<String?>(null)}
 var qrTitle by remember{mutableStateOf("")}
 var safetyFor by remember{mutableStateOf<Pair<StoreApp,File>?>(null)}
 var wishlist by remember{mutableStateOf(
  (prefs.getStringSet("wishlist",emptySet())?:emptySet()).toSet())}
 var recentlyViewed by remember{mutableStateOf(
  (prefs.getString("recentlyViewed","")?:"").split("\n").filter{it.isNotBlank()})}
 fun openApp(a:StoreApp){detail=a
  recentlyViewed=(listOf(a.id)+recentlyViewed.filter{it!=a.id}).take(10)
  prefs.edit().putString("recentlyViewed",recentlyViewed.joinToString("\n")).apply()}
 fun clearRecentlyViewed(){recentlyViewed=emptyList()
  prefs.edit().remove("recentlyViewed").apply()
  Toast.makeText(ctx,"Recently viewed cleared",Toast.LENGTH_SHORT).show()}
 var accentName by remember{mutableStateOf(prefs.getString("accent","Red")?:"Red")}
 val localCounts=remember{mutableStateMapOf<String,Int>()}
 LaunchedEffect(Unit){ACCENTS.firstOrNull{it.first==accentName}?.let{accentState.value=it.second}
  profileNameState.value=(prefs.getString("profileName","Gyan")?:"Gyan").ifBlank{"Gyan"}
  profileColorState.value=prefs.getString("profileColor","Blue")?:"Blue"
  prefs.all.forEach{(k,v)->if(k.startsWith("dlcount_")&&v is Int)
   localCounts[k.removePrefix("dlcount_")]=v}}
 fun toggleWish(a:StoreApp){wishlist=if(a.id in wishlist)wishlist-a.id else wishlist+a.id
  prefs.edit().putStringSet("wishlist",wishlist).apply()
  Toast.makeText(ctx,if(a.id in wishlist)"Saved to Wishlist" else "Removed from Wishlist",
   Toast.LENGTH_SHORT).show()}
 val downloads=remember{mutableStateMapOf<String,Dl>()}
 val queue=remember{mutableStateListOf<String>()}
 val queueRequests=remember{mutableMapOf<String,StoreApp>()}
 var activeDl by remember{mutableStateOf<String?>(null)}
 var autoUpdate by remember{mutableStateOf(prefs.getBoolean("autoUpdate",false))}
 val jobs=remember{mutableMapOf<String,Job>()}
 val paused=remember{mutableStateMapOf<String,Boolean>()}
 var allPaused by remember{mutableStateOf(false)}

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
    parsed.forEach{a->val v=installedVcOf(ctx,a.pkg)
     if(v>=0&&a.versionCode>v){
      val key="histUpd_"+a.id+"_"+a.versionCode
      if(!prefs.getBoolean(key,false)){prefs.edit().putBoolean(key,true).apply()
       HistoryLog.add(ctx,"Update available",a.name,
        "versionCode $v",a.versionName+" (versionCode "+a.versionCode+")")}}}
    if(manual)Toast.makeText(ctx,"Catalog updated",Toast.LENGTH_SHORT).show()}
  }catch(e:Exception){withContext(Dispatchers.Main){offline=!isOnline(ctx)
    if(manual)Toast.makeText(ctx,
     if(isOnline(ctx))"Check failed: ${e.message}. Showing saved catalog."
     else "You are offline. Showing saved catalog.",Toast.LENGTH_LONG).show()}}
  finally{withContext(Dispatchers.Main){checking=false}}}}

 LaunchedEffect(Unit){
  val cache=File(ctx.filesDir,"catalog_cache.json")
  catalogFetchedAtState.value=prefs.getLong("catalogFetchedAt",0L)
  if(cache.exists()&&cache.length()>0){try{apps=parseCatalog(cache.readText())
   catalogFromCache=true;catalogSourceState.value="Saved catalog (offline copy)"
   if(catalogFetchedAtState.value<=0)
    catalogFetchedAtState.value=cache.lastModified()}catch(e:Exception){
   apps=parseCatalog(ctx.assets.open("catalog.json").bufferedReader().readText())
   catalogSourceState.value="Bundled catalog"}}
  else{apps=parseCatalog(ctx.assets.open("catalog.json").bufferedReader().readText())
   catalogSourceState.value="Bundled catalog"}
  storeVcSeen=catalogStoreVc
  offline=!isOnline(ctx)
  checkUpdates(false)}
 LaunchedEffect(tab,detail){refresh++}
 LaunchedEffect(apps){if(startAppId.isNotBlank()&&!startAppHandled&&apps.isNotEmpty()){
  startAppHandled=true;apps.firstOrNull{it.id==startAppId}?.let{openApp(it)}}}
 // Keep the home-screen widget count in step with the catalog check.
 LaunchedEffect(apps,storeVcSeen){
  if(apps.isNotEmpty()){
   val n=apps.count{val v=installedVcOf(ctx,it.pkg);v>=0&&it.versionCode>v}+
    (if(storeVcSeen>STORE_VC)1 else 0)
   withContext(Dispatchers.IO){updateStoreWidget(ctx,n);updateLauncherBadge(ctx,n)
    val quick=apps.firstOrNull{val v=installedVcOf(ctx,it.pkg);v>=0&&it.versionCode>v}
     ?:apps.firstOrNull{installedVcOf(ctx,it.pkg)<0}
     ?:apps.firstOrNull{it.featured}?:apps.firstOrNull()
    if(quick!=null){val qv=installedVcOf(ctx,quick.pkg)
     updateQuickWidget(ctx,quick.id,quick.name,when{
      qv in 0 until quick.versionCode->"Update available: "+quick.versionName+" — tap to update"
      qv<0->"Free • "+quick.versionName+" — tap to install"
      else->"Installed and up to date — tap to open"})}}}}
 // Surface partial downloads saved before an app restart, ready to resume.
 var partialScanDone by remember{mutableStateOf(false)}
 LaunchedEffect(apps){
  if(apps.isNotEmpty()&&!partialScanDone){partialScanDone=true
   val dir=File(ctx.filesDir,"downloads")
   apps.forEach{a->val part=File(dir,a.id+".part")
    if(part.exists()&&part.length()>0&&downloads[a.id]==null){
     val meta=a.url+"|"+a.sizeBytes+"|"+a.versionCode
     if(prefs.getString("partialMeta_"+a.id,"")==meta&&
       (a.sizeBytes<=0||part.length()<a.sizeBytes))
      downloads[a.id]=Dl.Failed("Paused download saved: "+
       fmtSize(part.length())+" of "+fmtSize(a.sizeBytes)+
       ". Tap Retry to resume where the server allows it.")}}}}

 var processQueue:()->Unit={}
 var processPendingRef:()->Unit={}
 var pendingInstall by remember{mutableStateOf<File?>(null)}
 var appResumed by remember{mutableStateOf(true)}
 // Pending installs survive process death: a download that finished in
 // the background must still open the installer when R2 Store returns,
 // even if Android killed the process meanwhile. (Single in-memory slot
 // was a root cause of "second tap / re-download" reports.)
 val pendingInstalls=remember{mutableStateListOf<Pair<String,String>>().apply{
  (prefs.getString("pendingInstalls","")?:"").split("\n")
   .filter{it.contains("|")}.forEach{val p=it.split("|",limit=2)
    if(p.size==2)add(p[0] to p[1])}}}
 fun persistPending(){prefs.edit().putString("pendingInstalls",
  pendingInstalls.joinToString("\n"){it.first+"|"+it.second}).apply()}
 fun addPending(a:StoreApp,file:File){
  pendingInstalls.removeAll{it.first==a.id}
  pendingInstalls+=a.id to file.absolutePath;persistPending()}
 fun removePending(id:String){
  if(pendingInstalls.removeAll{it.first==id})persistPending()}
 fun install(file:File,app:StoreApp?=null):Boolean{
  if(!file.exists()){
   installStatus="Downloaded file is missing. Tap Install to download again."
   Toast.makeText(ctx,installStatus,Toast.LENGTH_LONG).show();return false}
  if(Build.VERSION.SDK_INT>=26&&!ctx.packageManager.canRequestPackageInstalls()){
   // Remember the file (persisted): when the user returns after allowing
   // installs, the installer opens by itself, no second Install tap.
   pendingInstall=file
   if(app!=null)addPending(app,file)
   prefs.edit().putString("pendingInstallPath",file.absolutePath).apply()
   installStatus="Allow R2 Store to install apps. The install will open by itself when you come back."
   Toast.makeText(ctx,installStatus,Toast.LENGTH_LONG).show()
   try{ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+ctx.packageName)))}
   catch(e:Exception){Toast.makeText(ctx,"Open Settings, Apps, R2 Store, Install unknown apps, and allow it.",Toast.LENGTH_LONG).show()}
   return true}
  return try{
   val uri=FileProvider.getUriForFile(ctx,"com.gyan.r2store.files",file)
   val intent=Intent(Intent.ACTION_VIEW)
    .setDataAndType(uri,"application/vnd.android.package-archive")
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
   intent.clipData=ClipData.newUri(ctx.contentResolver,app?.name?:"App",uri)
   // Grant read to the actual installer package(s) on this phone (Vivo /
   // OEM installers are not always com.android.packageinstaller).
   val installers=mutableSetOf("com.android.packageinstaller",
    "com.google.android.packageinstaller")
   try{ctx.packageManager.queryIntentActivities(intent,0)
     .forEach{installers+=it.activityInfo.packageName}}catch(e:Exception){}
   installers.forEach{pkg->try{ctx.grantUriPermission(pkg,uri,
     Intent.FLAG_GRANT_READ_URI_PERMISSION)}catch(e:Exception){}}
   ctx.startActivity(intent)
   prefs.edit().remove("pendingInstallPath").apply()
   if(app!=null)removePending(app.id)
   installStatus="Installer opened"+(if(app!=null)" for "+app.name else "")+
    " — confirm in Android's install screen."
   true
  }catch(e:Exception){
   installStatus="Android could not open the installer: "+(e.message?:"unknown error")+
    ". The download is saved — tap Install to try again."
   false}}
 // Resume after installer / unknown-apps screen: refresh installed state
 // and continue any pending install by itself.
 val lifecycleOwner=ctx as? androidx.activity.ComponentActivity
 DisposableEffect(lifecycleOwner){
  val obs=androidx.lifecycle.LifecycleEventObserver{_,event->
   if(event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE)appResumed=false
   if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME){appResumed=true
    refresh++
    val f=pendingInstall?:prefs.getString("pendingInstallPath","")
     ?.takeIf{it.isNotBlank()}?.let{File(it)}?.takeIf{it.exists()}
    if(f!=null&&(Build.VERSION.SDK_INT<26||ctx.packageManager.canRequestPackageInstalls())){
     pendingInstall=null
     val app=pendingInstalls.firstOrNull{it.second==f.absolutePath}
      ?.let{p->apps.firstOrNull{it.id==p.first}}
     install(f,app)}
    else processPendingRef()}}
  lifecycleOwner?.lifecycle?.addObserver(obs)
  onDispose{lifecycleOwner?.lifecycle?.removeObserver(obs)}}
 // One tap on Install/Update is enough: download, automatic safety check
 // in the background, then Android's installer opens by itself. The
 // safety dialog only appears when the check really fails.
 fun autoInstall(a:StoreApp,file:File){
  installStatus=a.name+" downloaded. Checking file and opening install…"
  Toast.makeText(ctx,a.name+" downloaded. Opening install…",Toast.LENGTH_SHORT).show()
  scope.launch(Dispatchers.IO){
   val sf=try{safetyCheck(ctx,a,file)}catch(e:Exception){null}
   withContext(Dispatchers.Main){
    if(sf!=null&&safetyPassed(a,sf)){
     HistoryLog.add(ctx,"Install opened",a.name,
      "versionCode "+installedVcOf(ctx,a.pkg),a.versionName)
     // NEVER stop the foreground service before the installer is
     // launched: stopping it first killed the background-launch /
     // FGS-start exemption, the ready notification silently failed,
     // and the user had to tap Install a second time.
     if(pinEnabled){pinPromptFor=a to file
      installStatus=a.name+" is ready. Enter the PIN to install."
      if(!appResumed){addPending(a,file)
       DownloadBridge.installReady(ctx,a.id,a.name,file,true)}
      else removePending(a.id)}
     else if(appResumed){
      if(install(file,a))DownloadBridge.stop(ctx)
      else{addPending(a,file)
       DownloadBridge.installReady(ctx,a.id,a.name,file,false)}}
     else{
      // Background: Android blocks silent installer starts, so post a
      // full-screen-intent ready notification AND persist the pending
      // install — returning to R2 Store opens the installer by itself.
      addPending(a,file)
      installStatus=a.name+" is ready to install. Tap the notification, or open R2 Store and the installer opens by itself."
      DownloadBridge.installReady(ctx,a.id,a.name,file,false)}
     processQueue()
    }else{DownloadBridge.stop(ctx);removePending(a.id)
     installStatus=if(sf?.signerMismatch==true)
      a.name+": signature mismatch — the installed copy was signed with a different key, so Android cannot update it in place. Uninstall the old "+a.name+" once, then install again."
      else a.name+": safety check did not pass, install stopped. See the details."
     safetyFor=a to file}}}}
 fun makeSelfApp():StoreApp=StoreApp("r2store-self","R2 Store","Gyan","Tools",
  "Store self-update","R2 Store update downloaded from the official store link.",
  "Update to R2 Store "+catalogStoreVn,"com.gyan.r2store",catalogStoreVn,
  catalogStoreVc,catalogStoreSize,catalogStoreUrl,"apk",catalogStoreSha,false,"",
  emptyList(),null,0,emptyList(),true,"","")
 fun processPendingInstall(){
  if(!appResumed||pinPromptFor!=null||safetyFor!=null)return
  if(pendingInstalls.isEmpty())return
  val (id,path)=pendingInstalls.first()
  val file=File(path)
  val app=apps.firstOrNull{it.id==id}
   ?:if(id=="r2store-self")makeSelfApp() else null
  if(!file.exists()||app==null){removePending(id)
   if(pendingInstalls.isNotEmpty())processPendingInstall();return}
  if(installedVcOf(ctx,app.pkg)>=app.versionCode){removePending(id)
   if(pendingInstalls.isNotEmpty())processPendingInstall();return}
  // autoInstall clears the pending entry when the installer opens;
  // in background it re-queues, so only run while resumed (checked above).
  autoInstall(app,file)}
 processPendingRef={processPendingInstall()}
 LaunchedEffect(appResumed,apps){if(appResumed&&apps.isNotEmpty())
  processPendingInstall()}
 // Restore "downloaded, ready to install" after process death so the
 // button says Install (not Update + full re-download) and one tap works.
 var doneRestoreDone by remember{mutableStateOf(false)}
 LaunchedEffect(apps){
  if(apps.isNotEmpty()&&!doneRestoreDone){doneRestoreDone=true
   withContext(Dispatchers.IO){
    val dir=File(ctx.filesDir,"downloads")
    val restored=mutableListOf<Pair<String,File>>()
    (apps+listOf(makeSelfApp())).forEach{a->
     val f=File(dir,a.id+".apk")
     if(f.exists()&&f.length()>0&&downloads[a.id]==null&&
       installedVcOf(ctx,a.pkg)<a.versionCode){
      try{val pi=ctx.packageManager.getPackageArchiveInfo(f.absolutePath,0)
       val vc=if(pi==null)-1 else if(Build.VERSION.SDK_INT>=28)
        pi.longVersionCode.toInt() else @Suppress("DEPRECATION")pi.versionCode
       if(pi!=null&&pi.packageName==a.pkg&&vc==a.versionCode)
        restored+=a.id to f}catch(e:Exception){}}}
    withContext(Dispatchers.Main){restored.forEach{(id,f)->
     if(downloads[id]==null)downloads[id]=Dl.Done(f)}}}}}
 fun refreshQueuePositions(){queue.forEachIndexed{i,id->downloads[id]=Dl.Queued(i+1)}}
 fun cancelQueued(a:StoreApp){if(queue.remove(a.id)){queueRequests.remove(a.id);downloads[a.id]=Dl.Idle
   refreshQueuePositions()
   Toast.makeText(ctx,a.name+" removed from download queue",Toast.LENGTH_SHORT).show()}}
 fun moveQueued(a:StoreApp,delta:Int){
  val i=queue.indexOf(a.id);if(i<0)return
  val j=(i+delta).coerceIn(0,queue.lastIndex);if(i==j)return
  queue.removeAt(i);queue.add(j,a.id);refreshQueuePositions()
  Toast.makeText(ctx,a.name+" is now #${j+1} in the download queue",
   Toast.LENGTH_SHORT).show()}
 fun moveQueuedTop(a:StoreApp){
  if(queue.remove(a.id)){queue.add(0,a.id);refreshQueuePositions()
   Toast.makeText(ctx,a.name+" will download next",Toast.LENGTH_SHORT).show()}}
 fun downloadNow(a:StoreApp){
  if(jobs[a.id]?.isActive==true)return
  activeDl=a.id;downloads[a.id]=Dl.Running(0)
  paused[a.id]=false
  // Island / status-bar progress with Pause and Cancel (no popup).
  DownloadBridge.onPause={paused[a.id]=true}
  DownloadBridge.onResume={paused[a.id]=false}
  DownloadBridge.onCancel={jobs[a.id]?.cancel()}
  DownloadBridge.start(ctx,a.id,a.name)
  jobs[a.id]=scope.launch(Dispatchers.IO){
   val dir=File(ctx.filesDir,"downloads").apply{mkdirs()}
   val part=File(dir,a.id+".part")
   // Resume state: the .part file itself plus this meta record, so a partial
   // download from an older version/URL is never resumed by mistake.
   val meta=a.url+"|"+a.sizeBytes+"|"+a.versionCode
   var dailyRecordedUpTo=-1L
   try{
    if(prefs.getString("partialMeta_"+a.id,"")!=meta&&part.exists())part.delete()
    if(a.sizeBytes>0&&part.exists()&&part.length()>a.sizeBytes)part.delete()
    var resumedFrom=if(part.exists())part.length() else 0L
    var done=resumedFrom
    val alreadyComplete=a.sizeBytes>0&&resumedFrom==a.sizeBytes
    if(!alreadyComplete){
     fun openConn(url:String):HttpURLConnection{
      val c=URL(url).openConnection() as HttpURLConnection
      c.instanceFollowRedirects=true;c.connectTimeout=15000;c.readTimeout=30000
      c.setRequestProperty("User-Agent","R2Store/1.6")
      if(resumedFrom>0)c.setRequestProperty("Range","bytes="+resumedFrom+"-")
      return c}
     var conn=openConn(a.url)
     var code=conn.responseCode; var hops=0
     while(code in 300..399&&hops<6){val loc=conn.getHeaderField("Location")?:break;conn.disconnect()
      conn=openConn(loc);code=conn.responseCode;hops++}
     if(code==416&&resumedFrom>0){
      // Server says the saved range is not satisfiable: the partial file
      // does not match the current file, so discard it and start fresh.
      conn.disconnect();part.delete();resumedFrom=0;done=0
      prefs.edit().remove("partialMeta_"+a.id).remove("partialBytes_"+a.id).apply()
      throw Exception("Saved partial download did not match the server file, so it was discarded. Tap Retry to download from the start.")}
     if(code!=200&&code!=206)throw Exception("Server returned $code")
     val append=code==206&&resumedFrom>0
     if(!append){resumedFrom=0;done=0}
     // If the server ignored the Range request (200 instead of 206) the
     // download honestly restarts from zero; resumedFrom is reset above.
     val total=when{
      a.sizeBytes>0->a.sizeBytes
      append&&conn.contentLengthLong>0->resumedFrom+conn.contentLengthLong
      conn.contentLengthLong>0->conn.contentLengthLong
      else->1L}
     prefs.edit().putString("partialMeta_"+a.id,meta)
      .putLong("partialBytes_"+a.id,done).apply()
     // Daily download limit accounting: only bytes fetched in this run
     // count (resumed bytes were counted when first downloaded).
     dailyRecordedUpTo=done
     val buf=ByteArray(64*1024)
     var lastT=System.currentTimeMillis(); var lastBytes=done; var speed=0.0
     var lastUiT=0L
     conn.inputStream.use{input->
      FileOutputStream(part,append).use{out->
       while(true){
        while(paused[a.id]==true){withContext(Dispatchers.Main){
          val pp=(done*100/total).toInt().coerceIn(0,100)
          downloads[a.id]=Dl.Running(pp,true,0,-1,resumedFrom)
          DownloadBridge.update(ctx,pp,true)};delay(300)
         lastT=System.currentTimeMillis();lastBytes=done}
        if(!isActive)throw CancellationException()
        val n=input.read(buf);if(n<0)break;out.write(buf,0,n);done+=n
        val now=System.currentTimeMillis()
        if(now-lastT>=400){val inst=(done-lastBytes)*1000.0/(now-lastT)
         speed=if(speed==0.0)inst else speed*0.7+inst*0.3;lastT=now;lastBytes=done
         prefs.edit().putLong("partialBytes_"+a.id,done).apply()
         if(done>dailyRecordedUpTo){
          recordDailyBytes(ctx,done-dailyRecordedUpTo)
          dailyRecordedUpTo=done}}
        val pct=(done*100/total).toInt().coerceIn(0,100)
        val eta=if(speed>0)((total-done)/speed).toLong() else -1
        val nowUi=System.currentTimeMillis()
        if(nowUi-lastUiT>=250||pct>=100){lastUiT=nowUi
         withContext(Dispatchers.Main){
          downloads[a.id]=Dl.Running(pct,false,speed.toLong(),eta,resumedFrom)
          DownloadBridge.update(ctx,pct,false)}}}}}}
    if(dailyRecordedUpTo>=0&&done>dailyRecordedUpTo)
     recordDailyBytes(ctx,done-dailyRecordedUpTo)
    if(a.sizeBytes>0&&done!=a.sizeBytes)
     throw Exception("Download incomplete: got $done of ${a.sizeBytes} bytes. Partial file kept — tap Retry to resume.")
    if(a.sha!=null){val md=MessageDigest.getInstance("SHA-256")
     part.inputStream().use{val b=ByteArray(64*1024);while(true){val n=it.read(b);if(n<0)break;md.update(b,0,n)}}
     val hex=md.digest().joinToString(""){"%02x".format(it)}
     if(hex!=a.sha){part.delete()
      prefs.edit().remove("partialMeta_"+a.id).remove("partialBytes_"+a.id).apply()
      throw Exception("File check failed (SHA-256). Download again.")}}
    val apk=File(dir,a.id+".apk")
    if(a.archive=="zip"){var found=false
     ZipInputStream(part.inputStream()).use{z->var e=z.nextEntry
      while(e!=null){if(e.name.endsWith(".apk",true)){
       apk.outputStream().use{out->val buf=ByteArray(64*1024);var copied=0L
        while(true){val n=z.read(buf);if(n<0)break;copied+=n
         if(copied>600_000_000L)throw Exception("APK inside zip is too large")
         out.write(buf,0,n)}};found=true;break};e=z.nextEntry}}
     part.delete();if(!found||!apk.exists()||apk.length()<=0)
      throw Exception("No APK inside the downloaded zip")
    }else{apk.delete()
     if(!part.renameTo(apk)||!apk.exists()||apk.length()<=0)
      throw Exception("Downloaded file could not be saved. Tap Retry.")}
    prefs.edit().remove("partialMeta_"+a.id).remove("partialBytes_"+a.id).apply()
    backendPostDownload(a.id)
    HistoryLog.add(ctx,"Downloaded",a.name,
     "versionCode "+installedVcOf(ctx,a.pkg),a.versionName)
    withContext(Dispatchers.Main){activeDl=null;downloads[a.id]=Dl.Done(apk)
     val n=(prefs.getInt("dlcount_"+a.id,0))+1
     prefs.edit().putInt("dlcount_"+a.id,n).apply();localCounts[a.id]=n
     // Keep the foreground service alive until autoInstall has opened
     // the installer / posted the ready notification; stopping it here
     // lost the background-launch exemption and the installer never
     // appeared, so the user had to tap Install again.
     autoInstall(a,apk)}
   }catch(e:CancellationException){
    if(dailyRecordedUpTo>=0&&part.exists()&&part.length()>dailyRecordedUpTo)
     recordDailyBytes(ctx,part.length()-dailyRecordedUpTo)
    // Keep the partial file so the next attempt can resume.
    prefs.edit().putString("partialMeta_"+a.id,meta)
     .putLong("partialBytes_"+a.id,if(part.exists())part.length() else 0).apply()
    withContext(Dispatchers.Main){activeDl=null;DownloadBridge.stop(ctx)
     downloads[a.id]=if(part.exists()&&part.length()>0)
      Dl.Failed("Download stopped. ${fmtSize(part.length())} saved — tap Retry to resume.")
      else Dl.Idle
     processQueue()}}
   catch(e:Exception){
    if(dailyRecordedUpTo>=0&&part.exists()&&part.length()>dailyRecordedUpTo)
     recordDailyBytes(ctx,part.length()-dailyRecordedUpTo)
    prefs.edit().putString("partialMeta_"+a.id,meta)
     .putLong("partialBytes_"+a.id,if(part.exists())part.length() else 0).apply()
    withContext(Dispatchers.Main){activeDl=null;DownloadBridge.stop(ctx)
     val kept=if(part.exists()&&part.length()>0&&
       (a.sizeBytes<=0||part.length()<a.sizeBytes))
      " Partial download saved (${fmtSize(part.length())}) — tap Retry to resume where the server allows it."
      else ""
     installStatus=a.name+" download failed: "+(e.message?:"unknown error")
     downloads[a.id]=Dl.Failed((e.message?:"Download failed")+kept)
     processQueue()}}
  }}

 fun enqueueDownload(a:StoreApp,skipStorageCheck:Boolean=false){
  if(!skipStorageCheck&&a.sizeBytes>0){
   val free=freeSpaceBytes(ctx);val need=a.sizeBytes+50_000_000L
   // Only interrupt when it truly cannot fit; warning at need*2 forced a
   // second tap on most installs (one-tap root cause).
   if(free<need){storageWarnFor=a;return}}
  if(wifiOnly&&!isOnWifi(ctx)){
   Toast.makeText(ctx,"Wi-Fi only downloads is ON and you are not on Wi-Fi. Download blocked to save mobile data. Connect to Wi-Fi or turn the toggle off in Profile.",
    Toast.LENGTH_LONG).show();return}
  val partFile=File(File(ctx.filesDir,"downloads"),a.id+".part")
  val remaining=(a.sizeBytes-(if(partFile.exists())partFile.length() else 0L))
   .coerceAtLeast(0)
  val dailyBlock=dailyLimitBlockMessage(ctx,a.name,remaining)
  if(dailyBlock!=null){
   Toast.makeText(ctx,dailyBlock,Toast.LENGTH_LONG).show();return}
  if(jobs[a.id]?.isActive==true||a.id in queue){
   Toast.makeText(ctx,a.name+" is already downloading",Toast.LENGTH_SHORT).show();return}
  installStatus="Downloading "+a.name+" "+a.versionName+"…"
  if(activeDl==null&&safetyFor==null&&!allPaused)downloadNow(a)
  else{queue+=a.id;queueRequests[a.id]=a;refreshQueuePositions()
   Toast.makeText(ctx,a.name+" will download after the current one. Progress shows on the island / notification.",
    Toast.LENGTH_SHORT).show()}}
 processQueue={
  if(activeDl==null&&safetyFor==null&&!allPaused){
   val nextId=queue.firstOrNull()
   if(nextId!=null){queue.removeAt(0);refreshQueuePositions()
    val next=queueRequests.remove(nextId)
     ?:apps.firstOrNull{it.id==nextId}?:selfApp?.takeIf{it.id==nextId}
    if(next!=null)downloadNow(next) else processQueue()}}}
 var autoUpdateKey by remember{mutableStateOf("")}
 LaunchedEffect(apps,autoUpdate,storeUnlocked){
  val key=apps.joinToString(","){it.id+"="+it.versionCode}
  if(autoUpdate&&storeUnlocked&&apps.isNotEmpty()&&key!=autoUpdateKey){
   autoUpdateKey=key
   val pending=apps.filter{val v=installedVc(it.pkg)
    v>=0&&it.versionCode>v&&downloads[it.id] !is Dl.Done}
   if(pending.isNotEmpty()){pending.forEach{enqueueDownload(it)}
    Toast.makeText(ctx,"Auto-update: downloading ${pending.size} update(s). Android will ask you to confirm each install.",
     Toast.LENGTH_LONG).show()}}}
 fun act(a:StoreApp){
  if(downloads[a.id] is Dl.Queued){cancelQueued(a);return}
  actionFor(a,installedVc(a.pkg),downloads[a.id]?:Dl.Idle,ctx,
   {enqueueDownload(a)},{paused[a.id]=!(paused[a.id]?:false)},{jobs[a.id]?.cancel()},
   {(downloads[a.id] as? Dl.Done)?.let{autoInstall(a,it.file)}})}

 fun pauseAllDownloads(){allPaused=true
  activeDl?.let{paused[it]=true}
  Toast.makeText(ctx,"All downloads paused. The queue is held until you resume.",
   Toast.LENGTH_SHORT).show()}
 fun resumeAllDownloads(){allPaused=false
  activeDl?.let{paused[it]=false}
  Toast.makeText(ctx,"Downloads resumed",Toast.LENGTH_SHORT).show()
  processQueue()}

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
 fun clearRecents(){recents=emptyList()
  prefs.edit().remove("recents").apply()
  Toast.makeText(ctx,"Search history cleared",Toast.LENGTH_SHORT).show()}
 fun queueApps(list:List<StoreApp>,label:String){
  val pending=list.filter{installedVc(it.pkg)<it.versionCode}
  if(pending.isEmpty()){
   Toast.makeText(ctx,"Nothing to install: these apps are already installed and up to date.",
    Toast.LENGTH_LONG).show();return}
  if(wifiOnly&&!isOnWifi(ctx)){
   Toast.makeText(ctx,"Wi-Fi only downloads is ON and you are not on Wi-Fi. Nothing was queued. Connect to Wi-Fi or turn the toggle off in Profile.",
    Toast.LENGTH_LONG).show();return}
  val totalSize=pending.sumOf{it.sizeBytes};val freeNow=freeSpaceBytes(ctx)
  val dailyBlockAll=dailyLimitBlockMessage(ctx,"These "+pending.size+
   " app(s) together",totalSize)
  if(dailyBlockAll!=null){
   Toast.makeText(ctx,dailyBlockAll+" Nothing was queued.",
    Toast.LENGTH_LONG).show();return}
  if(totalSize>0&&freeNow<totalSize+50_000_000L){
   Toast.makeText(ctx,"Not enough free storage: these apps need "+
    fmtSize(totalSize)+" plus working space, but only "+fmtSize(freeNow)+
    " is free. Free up space first (Profile, Storage cleaner). Nothing was queued.",
    Toast.LENGTH_LONG).show();return}
  if(totalSize>0&&freeNow<(totalSize+50_000_000L)*2)
   Toast.makeText(ctx,"Low storage warning: "+fmtSize(freeNow)+" free for a "+
    fmtSize(totalSize)+" download. Continuing.",Toast.LENGTH_LONG).show()
  pending.forEach{enqueueDownload(it,skipStorageCheck=true)}
  Toast.makeText(ctx,label+": downloading "+pending.size+
   " app(s) one by one. Android will ask you to confirm each install.",
   Toast.LENGTH_LONG).show()}
 fun installAllBundle(){queueApps(apps,"Install all")}

 fun selfUpdateApp():StoreApp=StoreApp("r2store-self","R2 Store","Gyan","Tools",
  "Store self-update","R2 Store update downloaded from the official store link.",
  "Update to R2 Store "+catalogStoreVn,"com.gyan.r2store",catalogStoreVn,
  catalogStoreVc,catalogStoreSize,catalogStoreUrl,"apk",catalogStoreSha,false,"",
  emptyList(),null,0,emptyList(),true,"","")
 fun startSelfUpdate(){val a=selfUpdateApp();selfApp=a
  val done=downloads[a.id] as? Dl.Done
  if(done!=null&&done.file.exists())autoInstall(a,done.file)
  else enqueueDownload(a)}
 LaunchedEffect(navRequestState.value){
  navRequestState.value?.let{(t,appId)->navRequestState.value=null
   detail=null;collection=null;showCompare=false;showPublish=false
   showDeveloper=false;tab=t
   if(appId.isNotBlank())apps.firstOrNull{it.id==appId}?.let{openApp(it)}}}
 BackHandler(enabled=storeUnlocked&&(detail!=null||collection!=null||
  showCompare||showPublish||showDeveloper||tab!=0)){
  when{showDeveloper->showDeveloper=false
   detail!=null->detail=null
   showCompare->showCompare=false
   showPublish->showPublish=false
   collection!=null->collection=null
   else->tab=0}}
 val storeUpdateAvailable=storeVcSeen>STORE_VC
 LaunchedEffect(storeUpdateAvailable){storeUpdateState.value=storeUpdateAvailable}
 val updates=apps.filter{val v=installedVc(it.pkg);v>=0&&it.versionCode>v}
 LaunchedEffect(updates.size,storeUpdateAvailable,wishlist.size){topUpdateBadgeState.value=updates.size+(if(storeUpdateAvailable)1 else 0);topWishlistBadgeState.value=wishlist.size}
 Box(Modifier.fillMaxSize().background(Bg)){
  if(!storeUnlocked){StoreLockScreen{storeUnlocked=true}}
  else AnimatedContent(targetState=if(showDeveloper)"developer" else detail?.id?:collection?.let{"col:"+it}?:("tab"+tab),
   transitionSpec={val ms=if(animationsOff())60 else 260
    (slideInHorizontally(tween(ms)){it/8}+fadeIn(tween(ms))) togetherWith
    (slideOutHorizontally(tween(ms)){-it/8}+fadeOut(tween(ms)))},label="screen"){key->
   // Opaque background per screen: without it the outgoing and
   // incoming screens overlap during the transition and text looks
   // doubled (scroll ghosting seen in Gyan's video).
   Box(Modifier.fillMaxSize().background(Bg)){
   if(showDeveloper){DeveloperScreen(apps,{showDeveloper=false},
     {openApp(it);showDeveloper=false},{installedVc(it.pkg)},downloads,
     {act(it)},wishlist,{toggleWish(it)},localCounts)}
   else if(collection!=null&&detail==null&&!showCompare&&!showPublish){
    CollectionScreen(collection!!,apps,{collection=null},{openApp(it)},
     {installedVc(it.pkg)},downloads,{act(it)},wishlist,{toggleWish(it)},localCounts)}
   else if(showCompare){CompareScreen(apps,{showCompare=false},{openApp(it);showCompare=false},
     {installedVc(it.pkg)},downloads,{act(it)},localCounts)}
   else if(showPublish){PublishScreen({showPublish=false})}
   else if(detail!=null){val d=apps.firstOrNull{it.id==detail!!.id}?:detail!!
    val related=(apps.filter{it.id!=d.id&&it.cat==d.cat}+
     apps.filter{it.id!=d.id&&it.cat!=d.cat})
    DetailScreen(d,installedVc(d.pkg),downloads[d.id]?:Dl.Idle,{detail=null},{act(d)},{shareApp(d)},
     d.id in wishlist,{toggleWish(d)},localCounts[d.id]?:0,
     {qrTitle="Get "+d.name+" on R2 Store";qrText=STORE_LINK+"#app="+d.id},
     related,{openApp(it)},{installedVc(it.pkg)},downloads,{act(it)},wishlist,{toggleWish(it)},localCounts,
     {betaApp->enqueueDownload(betaApp.copy(
       versionName=betaApp.betaVersionName.ifBlank{betaApp.versionName},
       versionCode=if(betaApp.betaVersionCode>0)betaApp.betaVersionCode else betaApp.versionCode,
       sizeBytes=if(betaApp.betaSizeBytes>0)betaApp.betaSizeBytes else betaApp.sizeBytes,
       url=betaApp.betaUrl,sha=betaApp.betaSha))},{showDeveloper=true},
     {tag->detail=null;query=tag;tab=1})
   }else{
    when(tab){
     0->HomeScreen(apps,cat,{cat=it},{openApp(it)},{installedVc(it.pkg)},downloads,{act(it)},{tab=1},
        offline,catalogFromCache,wishlist,{toggleWish(it)},localCounts,
        storeUpdateAvailable,catalogStoreVn,{startSelfUpdate()},
        downloads["r2store-self"]?:Dl.Idle,{installAllBundle()},{collection=it},
        recentlyViewed.mapNotNull{id->apps.firstOrNull{it.id==id}},
        {clearRecentlyViewed()})
     1->SearchScreen(apps,query,{query=it},{saveRecent(it.name);openApp(it)},recents,
        {query=it},{clearRecents()},
        {installedVc(it.pkg)},downloads,{act(it)},offline,wishlist,{toggleWish(it)},localCounts)
     2->AppsScreen(apps,cat,{cat=it},{openApp(it)},{installedVc(it.pkg)},downloads,{act(it)},ctx,
        offline,wishlist,{toggleWish(it)},localCounts,{showCompare=true},
        {installAllBundle()},startAppsMode)
     3->UpdatesScreen(updates,{openApp(it)},{act(it)},downloads,checking,lastChecked,
        offline,wishlist,{toggleWish(it)},localCounts,autoUpdate,
        {on->autoUpdate=on;prefs.edit().putBoolean("autoUpdate",on).apply()},
        {updates.forEach{a->if(downloads[a.id] is Dl.Done)act(a)
          else if(downloads[a.id] !is Dl.Queued)enqueueDownload(a)}},
        queue.mapNotNull{id->apps.firstOrNull{it.id==id}},{cancelQueued(it)},
        storeUpdateAvailable,catalogStoreVn,{startSelfUpdate()},
        downloads["r2store-self"]?:Dl.Idle,
        {a,f->autoInstall(a,f)},apps,{a,d->moveQueued(a,d)},
        {moveQueuedTop(it)},{installedVc(it.pkg)}){checkUpdates(true)}
     else->ProfileScreen(apps.size,updates.size,checking,lastChecked,{checkUpdates(true)},{shareStore()},
        offline,catalogFromCache,accentName,{name->accentName=name
         ACCENTS.firstOrNull{it.first==name}?.let{accentState.value=it.second}
         prefs.edit().putString("accent",name).apply()},
        {showPublish=true},{qrTitle="Get R2 Store";qrText=STORE_LINK},wishlist.size,
        autoUpdate,{on->autoUpdate=on;prefs.edit().putBoolean("autoUpdate",on).apply()},
        wifiOnly,{on->wifiOnly=on;prefs.edit().putBoolean("wifiOnly",on).apply()},
        pinEnabled,{on->pinEnabled=on},
        storeUpdateAvailable,catalogStoreVn,{startSelfUpdate()},
        downloads["r2store-self"]?:Dl.Idle,apps,wishlist,
        {list->queueApps(list,"Backup restore")},
        {ids->wishlist=wishlist+ids
         prefs.edit().putStringSet("wishlist",wishlist).apply()},
        recents.size,{clearRecents()},
        largeText,{on->largeText=on
         setFontSize(ctx,if(on)"Large" else "Default")},
        highContrast,{on->highContrast=on;highContrastState.value=on
         prefs.edit().putBoolean("highContrast",on).apply()},
        {a,f->autoInstall(a,f)},storePinEnabled,{on->storePinEnabled=on},
        {openApp(it)},{showDeveloper=true},{showTour=true},
        {wifiOnly=false;autoUpdate=false;largeText=false;highContrast=false
         accentName="Blue"})
    }}}}
  val imeOpen=WindowInsets.ime.getBottom(LocalDensity.current)>0
  if(storeUnlocked&&installStatus.isNotBlank())
   Box(Modifier.fillMaxSize().padding(horizontal=16.dp,vertical=92.dp),
    contentAlignment=Alignment.BottomCenter){
    Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Glass)
     .border(1.dp,LineStrong,RoundedCornerShape(18.dp))
     .padding(horizontal=14.dp,vertical=9.dp),
     verticalAlignment=Alignment.CenterVertically){
     Icon(Icons.Filled.Info,"Install status",tint=R2Red,
      modifier=Modifier.size(17.dp))
     Text("  "+installStatus,color=Ink,fontSize=12.sp,
      modifier=Modifier.weight(1f,false))
     IconButton(onClick={installStatus=""},modifier=Modifier.size(28.dp)){
      Icon(Icons.Filled.Close,"Dismiss install status",tint=Dim,
       modifier=Modifier.size(16.dp))}}}
  AnimatedVisibility(storeUnlocked&&detail==null&&collection==null&&
   !showPublish&&!showCompare&&!showDeveloper&&!imeOpen,
   enter=fadeIn(tween(200))+slideInVertically(tween(200)){it/2},
   exit=fadeOut(tween(150))+slideOutVertically(tween(150)){it/2}){
   Dock(tab,updates.size){tab=it}}
  if(storageWarnFor!=null){val a=storageWarnFor!!
   val free=freeSpaceBytes(ctx);val need=a.sizeBytes+50_000_000L
   val insufficient=free<need
   Dialog(onDismissRequest={storageWarnFor=null}){
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)
     .border(1.dp,Color(0x55FF9F0A),RoundedCornerShape(26.dp)).padding(22.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Icon(Icons.Filled.Warning,"Storage warning",tint=Color(0xFFFF9F0A),
       modifier=Modifier.size(24.dp))
      Text(if(insufficient)"  Not enough storage" else "  Low storage",
       color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)}
     Text(a.name+" needs "+fmtSize(a.sizeBytes)+" to download, plus about "+
      "50 MB working space to install ("+fmtSize(need)+" total). Free space "+
      "on this phone right now: "+fmtSize(free)+"."+
      if(insufficient)" The download will very likely fail or Android will "+
       "refuse the install. Free up space first (Profile, Storage cleaner), "+
       "then try again."
      else " It should fit, but space will be tight afterwards.",
      color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=10.dp))
     Row{
      OutlinedButton(onClick={storageWarnFor=null},shape=RoundedCornerShape(18.dp)){
       Text("Cancel",color=Ink)}
      Spacer(Modifier.width(10.dp))
      Button(onClick={storageWarnFor=null;enqueueDownload(a,skipStorageCheck=true)},
       colors=ButtonDefaults.buttonColors(
        containerColor=if(insufficient)Color(0xFFFF453A) else Ink,
        contentColor=if(insufficient)Color.White else OnInk),
       shape=RoundedCornerShape(18.dp)){
       Text(if(insufficient)"Download anyway" else "Continue download",
        fontWeight=FontWeight.SemiBold)}}}}}
  if(storeUnlocked&&showTour)TourOverlay{showTour=false
   prefs.edit().putBoolean("tourSeen",true).apply()}
  if(storeUnlocked&&qrText!=null)QrDialog(qrTitle,qrText!!){qrText=null}
  if(storeUnlocked&&safetyFor!=null){val (sa,sf)=safetyFor!!
   SafetyDialog(sa,sf,{safetyFor=null;processQueue()},
    {HistoryLog.add(ctx,"Install confirmed",sa.name,
      "versionCode "+installedVcOf(ctx,sa.pkg),sa.versionName)
     if(pinEnabled){pinPromptFor=sa to sf;safetyFor=null}
     else{safetyFor=null;install(sf,sa);processQueue()}})}
  if(storeUnlocked&&pinPromptFor!=null)PinPromptDialog(
   onCancel={pinPromptFor=null;processQueue()},
   onOk={val p=pinPromptFor!!;pinPromptFor=null;install(p.second,p.first)
    processQueue()})
 }}

fun actionFor(a:StoreApp,installed:Int,dl:Dl,ctx:Context,download:()->Unit,pause:()->Unit,cancel:()->Unit,installAgain:()->Unit){
 when(dl){is Dl.Running->pause();is Dl.Done->installAgain()
  else->if(installed>=a.versionCode){
    val i=ctx.packageManager.getLaunchIntentForPackage(a.pkg)
    if(i!=null)ctx.startActivity(i) else Toast.makeText(ctx,"App has no launcher screen",Toast.LENGTH_SHORT).show()
   }else download()}}

@Composable fun Dock(tab:Int,badge:Int,onTab:(Int)->Unit){
 // R2 Store's own expanding capsule dock: floating heavy-frosted
 // black/red capsule. Material is fully opaque with a soft scrim
 // behind it, so content/text scrolling underneath is never visible
 // or readable through the dock (no ghosting). Selected tab expands
 // with its label on a solid red pill; others stay icon only.
 val items=listOf(Triple("For you",Icons.Filled.Home,0),
  Triple("Apps",Icons.Filled.GridView,2),Triple("Search",Icons.Filled.Search,1),
  Triple("Updates",Icons.Filled.Download,3),Triple("You",Icons.Filled.Person,4))
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
  // Scrim: fades scrolling content into the background before it
  // reaches the dock, so nothing shows around/through the capsule.
  Box(Modifier.fillMaxWidth().height(124.dp).align(Alignment.BottomCenter)
   .background(Brush.verticalGradient(
    listOf(Color.Transparent,Bg.copy(alpha=0.88f),Bg))))
  Row(Modifier.padding(horizontal=16.dp,vertical=14.dp)
   .shadow(18.dp,RoundedCornerShape(50),clip=false)
   .clip(RoundedCornerShape(50)).background(DockGlass)
   .border(1.dp,if(lightThemeState.value)LineStrong else Color(0x33FF2A2A),
    RoundedCornerShape(50))
   .padding(horizontal=7.dp,vertical=7.dp)
   .animateContentSize(tween(300,easing=FastOutSlowInEasing)),
   verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.spacedBy(3.dp)){
   items.forEach{(label,icon,idx)->val sel=tab==idx
    val pill by animateColorAsState(
     if(sel)R2Red else Color.Transparent,tween(240),label="dockPill")
    Row(Modifier.clip(RoundedCornerShape(50)).background(pill)
     .pressScale().clickable{onTab(idx)}
     .padding(horizontal=if(sel)15.dp else 12.dp,vertical=9.dp)
     .animateContentSize(tween(300,easing=FastOutSlowInEasing)),
     verticalAlignment=Alignment.CenterVertically){
     Box(contentAlignment=Alignment.Center){
      Icon(icon,label,tint=if(sel)Color.White else Dim,
       modifier=Modifier.size(21.dp))
      if(idx==3&&badge>0)Box(Modifier.align(Alignment.TopEnd)
       .offset(11.dp,(-7).dp).size(16.dp).clip(CircleShape)
       .background(if(sel)Color.White else R2Red),
       contentAlignment=Alignment.Center){
       Text("$badge",color=if(sel)R2Red else Color.White,fontSize=9.sp,
        fontWeight=FontWeight.Bold,maxLines=1,softWrap=false)}}
     AnimatedVisibility(sel,
      enter=fadeIn(tween(200))+expandHorizontally(tween(280)),
      exit=fadeOut(tween(120))+shrinkHorizontally(tween(200))){
      Text("  "+label,color=Color.White,fontSize=13.sp,
       fontWeight=FontWeight.SemiBold,maxLines=1,softWrap=false)}}}}}}

// Fixed (sticky) top bar: stays pinned while the list scrolls under it.
// Opaque background + hairline divider so scrolled content never shows
// through or doubles up behind the header/search bar.
@Composable fun FixedTopBar(search:(@Composable ()->Unit)?=null){
 Column(Modifier.fillMaxWidth().background(Bg)){
  Header()
  if(search!=null)search()
  Spacer(Modifier.height(4.dp))
  Box(Modifier.fillMaxWidth().height(1.dp).background(Line))}}

@Composable fun TopBadgePill(icon:ImageVector,label:String,count:Int,onClick:()->Unit){
 Row(Modifier.clip(RoundedCornerShape(20.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(20.dp)).pressScale()
  .clickable{onClick()}.padding(horizontal=12.dp,vertical=8.dp),
  verticalAlignment=Alignment.CenterVertically){
  Icon(icon,label,tint=Ink,modifier=Modifier.size(19.dp))
  if(count>0){Spacer(Modifier.width(7.dp))
   Box(Modifier.clip(CircleShape).background(R2Red)
    .padding(horizontal=7.dp,vertical=2.dp),contentAlignment=Alignment.Center){
    Text("$count",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)}}}}

@Composable fun Header(){
 // Play-Store-system top bar in R2 black/red: R2 mark, update and
 // notification badge pills, profile avatar. Badges are real counts
 // (app updates + store update, wishlist saves), never fake numbers.
 Row(Modifier.fillMaxWidth().padding(16.dp,10.dp,16.dp,4.dp),
  verticalAlignment=Alignment.CenterVertically){
  Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color.Black)
   .border(1.dp,Color(0xFF5E0000),RoundedCornerShape(13.dp)),
   contentAlignment=Alignment.Center){
   Column(horizontalAlignment=Alignment.CenterHorizontally){
    Icon(Icons.Filled.ShoppingBag,"R2 Store",tint=R2Red,
     modifier=Modifier.size(17.dp))
    Text("R2",fontWeight=FontWeight.Bold,fontSize=10.sp,color=R2Red,
     lineHeight=10.sp)}}
  Spacer(Modifier.width(10.dp))
  Column{Text("R2 Store",fontSize=18.sp,fontWeight=FontWeight.Bold,color=Ink)
   if(storeUpdateState.value)Text("Update available — tap Updates",
    color=R2Red,fontSize=11.sp,fontWeight=FontWeight.SemiBold)
   else Text("Apps by Gyan",color=Dim,fontSize=11.sp)}
  Spacer(Modifier.weight(1f))
  TopBadgePill(Icons.Filled.CheckCircle,"Updates",topUpdateBadgeState.value){
   navRequestState.value=3 to ""}
  Spacer(Modifier.width(8.dp))
  TopBadgePill(Icons.Filled.Notifications,"Notifications",
   topUpdateBadgeState.value+topWishlistBadgeState.value){
   navRequestState.value=3 to ""}
  Spacer(Modifier.width(10.dp))
  Box(Modifier.size(38.dp).clip(CircleShape)
   .border(2.dp,R2Red,CircleShape).pressScale()
   .clickable{navRequestState.value=4 to ""}
   .background(Brush.linearGradient(listOf(Color(0xFF3A0000),Color(0xFF7A0A0A)))),
   contentAlignment=Alignment.Center){
   Text(profileInitial(),color=Color.White,fontWeight=FontWeight.Bold,fontSize=16.sp)}}}

@Composable fun SearchPill(query:String,onQuery:(String)->Unit,enabled:Boolean=true,onClick:()->Unit={},onMic:(()->Unit)?=null){
 Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=6.dp).height(44.dp)
  .clip(RoundedCornerShape(22.dp))
  .background(Card).border(1.dp,Line,RoundedCornerShape(22.dp))
  .clickable(enabled=!enabled){onClick()}.padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.Search,"Search",tint=Dim,modifier=Modifier.size(18.dp))
  Spacer(Modifier.width(8.dp))
  if(enabled)Box(Modifier.weight(1f),contentAlignment=Alignment.CenterStart){
   if(query.isEmpty())Text("Search apps",color=Dim,fontSize=14.sp)
   BasicTextField(value=query,onValueChange=onQuery,singleLine=true,
    textStyle=TextStyle(color=Ink,fontSize=14.sp),
    cursorBrush=SolidColor(Accent),modifier=Modifier.fillMaxWidth())}
  else Text("Search apps",color=Dim,fontSize=14.sp,modifier=Modifier.weight(1f))
  if(onMic!=null)IconButton(onClick=onMic,modifier=Modifier.size(36.dp)){
   Icon(Icons.Filled.Mic,"Voice search",tint=Accent,modifier=Modifier.size(20.dp))}}}

@Composable fun Segmented(options:List<String>,sel:String,onSel:(String)->Unit){
 LazyRow(contentPadding=PaddingValues(horizontal=16.dp,vertical=6.dp),
  horizontalArrangement=Arrangement.spacedBy(9.dp)){
  items(options){c->val s=sel==c
   Box(Modifier.clip(RoundedCornerShape(20.dp))
    .background(if(s)R2Red else Card)
    .border(1.dp,if(s)R2Red else Line,RoundedCornerShape(20.dp))
    .pressScale().clickable{onSel(c)}
    .padding(horizontal=15.dp,vertical=9.dp)){
    Text(c,color=if(s)Color.White else Dim,fontSize=13.sp,
     fontWeight=if(s)FontWeight.SemiBold else FontWeight.Normal)}}}}

@Composable fun CategorySwitch(cat:String,onCat:(String)->Unit)=
 Segmented(listOf("All","AI","Tools","Entertainment","Create"),cat,onCat)

@Composable fun AppIcon(a:StoreApp,size:Int=56){
 val pack=iconPackState.value
 val shape=RoundedCornerShape((size*0.28f).dp)
 val bg=when(pack){
  "Mono"->Brush.linearGradient(listOf(Color(0xFF2C2C34),Color(0xFF17171D)))
  "Accent"->Brush.linearGradient(listOf(Accent,Accent.copy(alpha=0.55f)))
  "Outline"->Brush.linearGradient(listOf(Card,Card))
  else->Brush.linearGradient(colorsFor(a))}
 Box(Modifier.size(size.dp).clip(shape).background(bg)
  .then(if(pack=="Outline")Modifier.border(1.dp,Accent,shape) else Modifier),
  contentAlignment=Alignment.Center){
  Icon(iconFor(a),a.name,
   tint=when(pack){"Mono"->Ink;"Accent"->Color.Black;"Outline"->Accent
    else->Color.White},
   modifier=Modifier.size((size/2).dp))}}

@Composable fun ActionButton(a:StoreApp,installed:Int,dl:Dl,onAction:()->Unit){
 val label=when(dl){is Dl.Queued->"Waiting"
  is Dl.Running->if(dl.paused)"Resume ${dl.pct}%" else "${dl.pct}%  ❚❚"
  is Dl.Done->"Install";is Dl.Failed->"Retry"
  else->when{installed<0->"Install";installed<a.versionCode->"Update";else->"Open"}}
 Column(horizontalAlignment=Alignment.CenterHorizontally){
  Button(onClick=onAction,
   modifier=Modifier.pressScale().widthIn(min=74.dp).height(36.dp),
   colors=ButtonDefaults.buttonColors(
   containerColor=if(label=="Open")Card2 else R2Red,
   contentColor=if(label=="Open")Ink else Color.White),
   shape=RoundedCornerShape(50),
   contentPadding=PaddingValues(horizontal=13.dp,vertical=0.dp)){
   Text(label,fontWeight=FontWeight.SemiBold,fontSize=13.sp,
    maxLines=1,softWrap=false)}
  if(dl is Dl.Running){LinearProgressIndicator(progress={dl.pct/100f},color=R2Red,
   trackColor=Card2,modifier=Modifier.width(74.dp).padding(top=5.dp)
    .clip(RoundedCornerShape(3.dp)))
   Text(if(dl.paused)"Paused" else fmtSpeed(dl.speedBps),
    color=Dim,fontSize=10.sp,maxLines=1,softWrap=false,
    modifier=Modifier.padding(top=3.dp))}
  if(dl is Dl.Queued)Text("Tap to cancel",color=Dim,fontSize=10.sp,
   maxLines=1,softWrap=false,modifier=Modifier.padding(top=3.dp))
  if(dl is Dl.Failed)Text("Tap Retry",color=Color(0xFFFF453A),fontSize=10.sp,
   maxLines=1,softWrap=false,modifier=Modifier.padding(top=3.dp))}}

@Composable fun VerifiedBadge(compact:Boolean=false){
 Row(verticalAlignment=Alignment.CenterVertically){
  Icon(Icons.Filled.Verified,"Verified developer",tint=Accent,
   modifier=Modifier.size(if(compact)16.dp else 18.dp))
  if(!compact)Text(" Verified developer",color=Accent,fontSize=13.sp,
   fontWeight=FontWeight.SemiBold)}}

@Composable fun AppCard(a:StoreApp,installed:Int,dl:Dl,onOpen:()->Unit,onAction:()->Unit,
 wished:Boolean=false,onWish:()->Unit={},local:Int=0,rank:Int?=null){
 // Compact Play-Store list row everywhere: 56dp icon, name (1 line,
 // ellipsis), by-dev/category, rating/size/age/Free on ONE ellipsised
 // line (Free is inline text, never a squeezed badge that wraps
 // vertically), small heart, small Install/Update/Open pill.
 Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp)
  .clip(RoundedCornerShape(20.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(20.dp)).pressScale()
  .clickable{onOpen()}.padding(horizontal=12.dp,vertical=10.dp),
  verticalAlignment=Alignment.CenterVertically){
  if(rank!=null)Text("$rank",color=if(rank==1)R2Red else Dim,
   fontWeight=FontWeight.Bold,fontSize=16.sp,maxLines=1,softWrap=false,
   modifier=Modifier.width(26.dp))
  AppIcon(a,56);Spacer(Modifier.width(12.dp))
  Column(Modifier.weight(1f)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text(a.name,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp,
     maxLines=1,overflow=TextOverflow.Ellipsis,
     modifier=Modifier.weight(1f,false))
    if(a.devVerified){Spacer(Modifier.width(4.dp));VerifiedBadge(compact=true)}
    if(favDevState.value&&a.dev=="Gyan"){
     Spacer(Modifier.width(4.dp))
     Icon(Icons.Filled.Star,"Favourite developer",tint=Color(0xFFFFD60A),
      modifier=Modifier.size(14.dp))}}
   Text("by "+a.dev+"  •  "+a.cat,color=Dim,fontSize=12.sp,maxLines=1,
    overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=1.dp))
   Text(ratingText(a)+"  •  "+fmtSize(a.sizeBytes)+"  •  "+a.ageRating+
    if(a.free||a.price.equals("Free",true))"  •  Free" else "  •  "+a.price,
    color=Dim,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis,
    modifier=Modifier.padding(top=1.dp))}
  Spacer(Modifier.width(4.dp))
  IconButton(onClick=onWish,modifier=Modifier.size(32.dp)){
   Icon(if(wished)Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
    if(wished)"Saved to Wishlist" else "Save to Wishlist",
    tint=if(wished)R2Red else Dim,modifier=Modifier.size(18.dp))}
  Spacer(Modifier.width(2.dp))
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

@Composable fun BundleCard(apps:List<StoreApp>,installed:(StoreApp)->Int,
 onInstallAll:()->Unit){
 val pending=apps.filter{installed(it)<it.versionCode}
 val total=pending.sumOf{it.sizeBytes}
 Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(24.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(24.dp)).padding(18.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Apps,"App bundle",tint=Accent,modifier=Modifier.size(22.dp))
   Text("  All apps bundle",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text(if(pending.isEmpty())
    "Every catalog app is already installed and up to date on this phone."
   else pending.size.toString()+" of "+apps.size+" catalog app(s) still to install or update ("+
    fmtSize(total)+" total): "+pending.joinToString(", "){it.name}+".",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Text("Downloads run one by one. Progress shows on the island / notification with Pause and Cancel. After each download the safety check runs automatically and Android opens the install screen.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=4.dp))
  Spacer(Modifier.height(10.dp))
  Button(onClick=onInstallAll,enabled=pending.isNotEmpty(),
   modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk,
    disabledContainerColor=Card2,disabledContentColor=Dim),
   shape=RoundedCornerShape(18.dp)){
   Text(if(pending.isEmpty())"All installed" else "Install all ("+pending.size+")",
    fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}

@Composable fun PlayChip(label:String,icon:ImageVector,selected:Boolean,onClick:()->Unit){
 Row(Modifier.clip(RoundedCornerShape(20.dp))
  .background(if(selected)R2Red else Card)
  .border(1.dp,if(selected)R2Red else Line,RoundedCornerShape(20.dp))
  .pressScale().clickable{onClick()}
  .padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
  Icon(icon,label,tint=if(selected)Color.White else Dim,modifier=Modifier.size(16.dp))
  Text("  "+label,color=if(selected)Color.White else Dim,fontSize=13.sp,
   fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal)}}

@Composable fun SectionTitle(title:String,sub:String=""){
 Column{Text(title,color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,letterSpacing=(-0.2).sp,
  maxLines=1,overflow=TextOverflow.Ellipsis,
  modifier=Modifier.padding(16.dp,14.dp,16.dp,2.dp))
  if(sub.isNotBlank())Text(sub,color=Dim,fontSize=12.sp,
   modifier=Modifier.padding(horizontal=16.dp,vertical=2.dp))}}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun HomeScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,onSearch:()->Unit,
 offline:Boolean=false,fromCache:Boolean=false,wishlist:Set<String> = emptySet(),
 onWish:(StoreApp)->Unit={},localCounts:Map<String,Int> = emptyMap(),
 storeUpdate:Boolean=false,storeVn:String="",onSelfUpdate:()->Unit={},
 selfDl:Dl=Dl.Idle,onInstallAll:()->Unit={},onCollection:(String)->Unit={},
 recentApps:List<StoreApp> = emptyList(),onClearRecent:()->Unit={}){
 // Play-Store-system home in R2 black/red: fixed top bar + search,
 // Top charts / Premium / Kids / Categories chips, hero event banner
 // with its app row, Suggested for you rows, charts, categories and
 // collections. Every section lists real catalog apps only.
 var mode by remember{mutableStateOf("For you")}
 val featuredPool=apps.filter{it.featured}.takeIf{it.size>1}?:apps
 val dayOfYear=Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
 val featured=if(featuredPool.isEmpty())null
  else featuredPool[(dayOfYear-1)%featuredPool.size]
 val list=apps.filter{cat=="All"||it.cat==cat}
 val ranked=apps.sortedWith(compareByDescending<StoreApp>{
  it.downloads+(localCounts[it.id]?:0)}.thenBy{it.name})
 val suggested=apps.sortedWith(compareByDescending<StoreApp>{
  (if(installed(it) in 0 until it.versionCode)3 else 0)+
  (if(it.id in wishlist)2 else 0)+(if(it.featured)1 else 0)}.thenBy{it.name})
 val premium=apps.filter{it.featured||it.devVerified}
  .ifEmpty{apps}
 val kids=apps.filter{it.ageRating.equals("Everyone",true)}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=120.dp)){
  stickyHeader{FixedTopBar{
   SearchPill("",{},enabled=false,onClick=onSearch)
   LazyRow(contentPadding=PaddingValues(horizontal=16.dp,vertical=7.dp),
    horizontalArrangement=Arrangement.spacedBy(9.dp)){
    item{PlayChip("Top charts",Icons.Filled.BarChart,mode=="Top charts"){mode="Top charts"}}
    item{PlayChip("Premium",Icons.Filled.Diamond,mode=="Premium"){mode="Premium"}}
    item{PlayChip("Kids",Icons.Filled.Star,mode=="Kids"){mode="Kids"}}
    item{PlayChip("Categories",Icons.Filled.Category,mode=="Categories"){mode="Categories"}}
    item{PlayChip("For you",Icons.Filled.Home,mode=="For you"){mode="For you"}}}}}
  item{Spacer(Modifier.height(6.dp));OfflineBanner(offline,fromCache)
   if(storeUpdate)StoreUpdateBanner(storeVn,selfDl,onSelfUpdate)}
  // Hero: clean generated header (no banner graphic, so no embedded
  // PREVIEW text, crop or overlay clash) + compact app row.
  if(featured!=null)item{EnterAnim(0){
   Column(Modifier.padding(horizontal=16.dp,vertical=8.dp)
    .clip(RoundedCornerShape(24.dp)).background(Card)
    .border(1.dp,Color(0x33FF2A2A),RoundedCornerShape(24.dp))){
    Column(Modifier.fillMaxWidth()
     .background(Brush.linearGradient(listOf(Color(0xFF3D0505),Color(0xFF12060A),Color.Black)))
     .pressScale().clickable{onOpen(featured)}
     .padding(horizontal=16.dp,vertical=14.dp)){
     Box(Modifier.clip(RoundedCornerShape(50))
      .background(R2Red.copy(alpha=0.22f))
      .padding(horizontal=10.dp,vertical=4.dp)){
      Text("Featured on R2 Store",color=Color.White,fontSize=11.sp,
       fontWeight=FontWeight.SemiBold,maxLines=1,softWrap=false)}
     Text(featured.name,color=Color.White,fontSize=22.sp,
      fontWeight=FontWeight.Bold,maxLines=1,
      overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=10.dp))
     Text(featured.sub+"  •  by "+featured.dev,color=Color(0xFFC9C9D1),
      fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis,
      modifier=Modifier.padding(top=2.dp))
     Text(featured.about,color=Color(0xFF9A9AA3),fontSize=12.sp,
      maxLines=2,overflow=TextOverflow.Ellipsis,
      modifier=Modifier.padding(top=6.dp))}
    AppCard(featured,installed(featured),downloads[featured.id]?:Dl.Idle,
     {onOpen(featured)},{onAction(featured)},featured.id in wishlist,
     {onWish(featured)},localCounts[featured.id]?:0)}}}
  item{AnnouncementBanner(apps,onOpen)}
  when(mode){
   "Top charts"->{
    item{SectionTitle("Top charts",
     "Ranked by catalog download counts plus downloads on this device. "+
     "There is no server download count yet, so this is not a worldwide chart.")}
    itemsIndexed(ranked){i,a->EnterAnim(i){
     AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
      a.id in wishlist,{onWish(a)},localCounts[a.id]?:0,rank=i+1)}}}
   "Premium"->{
    item{SectionTitle("Premium picks",
     "Featured and verified-developer apps by Gyan. Every app in R2 Store "+
     "is free to install — no fake prices.")}
    itemsIndexed(premium){i,a->EnterAnim(i){
     AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
      a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}}
   "Kids"->{
    item{SectionTitle("Kids",
     "Apps rated Everyone in the catalog. Only real catalog apps are shown.")}
    if(kids.isEmpty())item{Text("No Everyone-rated apps in the catalog yet.",
     color=Dim,modifier=Modifier.padding(16.dp))}
    itemsIndexed(kids){i,a->EnterAnim(i){
     AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
      a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}}
   "Categories"->{
    item{SectionTitle("Categories","Browse the real catalog categories.")
     val cats=listOf(
      Triple("AI","AI","Assistants and agents by Gyan"),
      Triple("Tools","Tools","Utilities for your phone"),
      Triple("Entertainment","Entertainment","Watch and play"),
      Triple("Create","Create","Make images and video"),
      Triple("All apps","All","Every app in R2 Store"))
     cats.forEach{(title,key,sub)->
      val count=if(key=="All")apps.size else apps.count{it.cat==key}
      Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=5.dp)
       .clip(RoundedCornerShape(20.dp)).background(Card).pressScale()
       .clickable{onCollection(key)}.padding(16.dp),
       verticalAlignment=Alignment.CenterVertically){
       Icon(when(key){"AI"->Icons.Filled.AutoAwesome;"Tools"->Icons.Filled.Build
         "Entertainment"->Icons.Filled.PlayCircle;"Create"->Icons.Filled.Brush
         else->Icons.Filled.Apps},title,tint=R2Red,modifier=Modifier.size(25.dp))
       Spacer(Modifier.width(14.dp))
       Column(Modifier.weight(1f)){
        Text(title,color=Ink,fontWeight=FontWeight.Bold,fontSize=16.sp)
        Text(sub,color=Dim,fontSize=12.sp)}
       Text(count.toString()+" app(s)",color=R2Red,fontSize=12.sp,
        fontWeight=FontWeight.SemiBold)
       Icon(Icons.Filled.ChevronRight,"Open "+title,tint=Dim,
        modifier=Modifier.size(20.dp))}}}}
   else->{
    item{SectionTitle("Suggested for you",
     "Based on updates, your Wishlist and featured apps on this phone.")}
    itemsIndexed(suggested.take(5)){i,a->EnterAnim(i){
     AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
      a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}}}
  if(apps.isNotEmpty())item{AppOfDaySection(apps,installed,downloads,
   onOpen,onAction,localCounts)}
  if(recentApps.isNotEmpty())item{RecentlyViewedSection(recentApps,onOpen,
   onClearRecent,installed,downloads,onAction,wishlist,onWish,localCounts)}
  if(apps.isNotEmpty())item{RecentlyUpdatedSection(apps,installed,downloads,
   onOpen,onAction,wishlist,onWish,localCounts)}
  if(apps.isNotEmpty())item{RecommendedSection(apps,installed,downloads,
   onOpen,onAction,wishlist,onWish,localCounts)}
  if(apps.isNotEmpty())item{
   SectionTitle("Collections","Curated groups from the catalog categories.")
   val cols=listOf(
    Triple("AI Apps","AI","Assistants and agents by Gyan"),
    Triple("Tools","Tools","Utilities for your phone"),
    Triple("Entertainment","Entertainment","Watch and play"),
    Triple("Create","Create","Make images and video"),
    Triple("All by Gyan","All","Every app in R2 Store"))
   LazyRow(contentPadding=PaddingValues(horizontal=16.dp,vertical=8.dp),
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    items(cols){(title,key,sub)->
     val count=if(key=="All")apps.size else apps.count{it.cat==key}
     Column(Modifier.width(164.dp).clip(RoundedCornerShape(22.dp)).background(Card)
      .pressScale().clickable{onCollection(key)}.padding(16.dp)){
      Icon(when(key){"AI"->Icons.Filled.AutoAwesome;"Tools"->Icons.Filled.Build
        "Entertainment"->Icons.Filled.PlayCircle;"Create"->Icons.Filled.Brush
        else->Icons.Filled.Apps},title,tint=R2Red,modifier=Modifier.size(26.dp))
      Text(title,color=Ink,fontWeight=FontWeight.Bold,fontSize=16.sp,
       modifier=Modifier.padding(top=10.dp))
      Text(sub,color=Dim,fontSize=12.sp)
      Text(count.toString()+" app(s)",color=R2Red,fontSize=12.sp,
       fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=6.dp))}}}}
  if(mode!="Top charts"){
   item{SectionTitle("Top charts",
    "Ranked on this device. Tap the Top charts chip for the full chart.")}
   itemsIndexed(ranked.take(3)){i,a->
    AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
     a.id in wishlist,{onWish(a)},localCounts[a.id]?:0,rank=i+1)}}
  if(apps.isNotEmpty())item{BundleCard(apps,installed,onInstallAll)}
  if(apps.isNotEmpty())item{AppNewsCard(apps,onOpen)}
  if(favDevState.value&&apps.isNotEmpty()){
   item{Row(Modifier.padding(16.dp,16.dp,16.dp,2.dp),
     verticalAlignment=Alignment.CenterVertically){
     Icon(Icons.Filled.Star,"Favourite developer",tint=Color(0xFFFFD60A),
      modifier=Modifier.size(20.dp))
     Text("  From your favourite developer",color=Ink,fontSize=19.sp,
      fontWeight=FontWeight.Bold)}}
   itemsIndexed(apps.filter{it.dev=="Gyan"}){i,a->EnterAnim(i){
    AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
     a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}}
  item{CategorySwitch(cat,onCat)
   SectionTitle(if(cat=="All")"All apps" else cat)}
  itemsIndexed(list){i,a->EnterAnim(i+1){
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
    a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}
  if(list.isEmpty())item{Text("No apps in this category yet.",color=Dim,
   modifier=Modifier.padding(16.dp))}}}

@Composable fun Chip(text:String,selected:Boolean=false,onClick:()->Unit){
 Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if(selected)Ink else Card2)
  .pressScale()
  .clickable{onClick()}.padding(horizontal=12.dp,vertical=6.dp)){
  Text(text,color=if(selected)OnInk else Ink,fontSize=12.sp,
   fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal)}}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun SearchScreen(apps:List<StoreApp>,query:String,onQuery:(String)->Unit,onOpen:(StoreApp)->Unit,
 recents:List<String>,onPick:(String)->Unit,onClearRecents:()->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,
 offline:Boolean=false,wishlist:Set<String> = emptySet(),onWish:(StoreApp)->Unit={},
 localCounts:Map<String,Int> = emptyMap()){
 var sizeFilter by remember{mutableStateOf("Any size")}
 var catFilter by remember{mutableStateOf("All categories")}
 var ratingFilter by remember{mutableStateOf("Any rating")}
 val scored=apps.map{a->a to fuzzyScore(a,query)}
 val list=scored.filter{(a,score)->
  (query.isBlank()||score>=0)&&
  (catFilter=="All categories"||a.cat==catFilter)&&
  (when(sizeFilter){"Small (<10 MB)"->a.sizeBytes<10_000_000
    "Medium (10-50 MB)"->a.sizeBytes>=10_000_000L&&a.sizeBytes<=50_000_000L
    "Large (>50 MB)"->a.sizeBytes>50_000_000;else->true})&&
  (when(ratingFilter){"Rated"->a.rating!=null;"New (not rated yet)"->a.rating==null
    else->true})}
  .sortedByDescending{it.second}.map{it.first}
 val fuzzyHint=query.isNotBlank()&&list.isNotEmpty()&&
  list.none{exactSearchMatch(it,query)}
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
  (apps.map{it.name}+apps.map{it.cat}.distinct()+
   apps.flatMap{it.tags}.distinct())
   .filter{it.contains(query,true)&&!it.equals(query,true)}.distinct().take(6)
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  stickyHeader{FixedTopBar{SearchPill(query,{onQuery(it.take(80))},onMic={startVoiceSearch()})}}
  item{Spacer(Modifier.height(6.dp));OfflineBanner(offline,false)
   Text("Filters",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,
    modifier=Modifier.padding(20.dp,4.dp,20.dp,0.dp))
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp,vertical=5.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(listOf("Any size","Small (<10 MB)","Medium (10-50 MB)","Large (>50 MB)")){f->
     Chip(f,sizeFilter==f){sizeFilter=f}}}
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp,vertical=5.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(listOf("All categories")+apps.map{it.cat}.distinct()){f->
     Chip(f,catFilter==f){catFilter=f}}}
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp,vertical=5.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(listOf("Any rating","Rated","New (not rated yet)")){f->
     Chip(f,ratingFilter==f){ratingFilter=f}}}
   Text(list.size.toString()+" app(s) match. Rating filter uses the catalog "+
    "rating; apps with no catalog rating yet count as New. Search is "+
    "spelling-tolerant: small typos still find apps.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))
   if(fuzzyHint)Text("Showing results for \""+query.trim()+
    "\" — no exact match, so spelling-tolerant (fuzzy) matches are shown.",
    color=Accent,fontSize=13.sp,fontWeight=FontWeight.SemiBold,
    modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))}
  if(query.isBlank()&&recents.isNotEmpty())item{
   Row(Modifier.padding(20.dp,6.dp,20.dp,2.dp),verticalAlignment=Alignment.CenterVertically){
    Text("Recent searches",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    Spacer(Modifier.weight(1f))
    OutlinedButton(onClick=onClearRecents,shape=RoundedCornerShape(16.dp),
     contentPadding=PaddingValues(horizontal=12.dp,vertical=4.dp)){
     Text("Clear search history",color=Ink,fontSize=12.sp)}}
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp,vertical=6.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(recents){r->Chip(r){onPick(r)}}}}
  if(suggestions.isNotEmpty())item{
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp,vertical=6.dp),
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    items(suggestions){s->Chip(s){onPick(s)}}}}
  item{QrScanCard(apps,onOpen)}
  itemsIndexed(list){i,a->EnterAnim(i){
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
    a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}
  if(list.isEmpty())item{Text(
   if(query.isBlank())"No app matches these filters. Try Any size / All categories / Any rating."
   else "No app found for \"$query\" with these filters.",
   color=Dim,modifier=Modifier.padding(20.dp))}}}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun AppsScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,ctx:Context,
 offline:Boolean=false,wishlist:Set<String> = emptySet(),onWish:(StoreApp)->Unit={},
 localCounts:Map<String,Int> = emptyMap(),onCompare:()->Unit={},
 onInstallAll:()->Unit={},initialMode:String=""){
 var mode by remember{mutableStateOf(
  if(initialMode in listOf("All Apps","My Apps","Wishlist"))initialMode
  else "All Apps")}
 val mine=apps.filter{installed(it)>=0}
 val wished=apps.filter{it.id in wishlist}
 val list=when(mode){"My Apps"->mine;"Wishlist"->wished
  else->apps.filter{cat=="All"||it.cat==cat}}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  stickyHeader{FixedTopBar()}
  item{Spacer(Modifier.height(6.dp));OfflineBanner(offline,false)
   Row(Modifier.padding(horizontal=20.dp,vertical=4.dp)){
    OutlinedButton(onClick=onCompare,shape=RoundedCornerShape(20.dp)){
     Icon(Icons.Filled.Compare,"Compare apps",tint=Ink,modifier=Modifier.size(18.dp))
     Text("  Compare two apps",color=Ink)}}
   if(apps.isNotEmpty())BundleCard(apps,installed,onInstallAll)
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
   Text(lastCheckedText(lastChecked)+"  •  auto-checks "+
    intervalLabel(updateIntervalState.value)+
    " (change in Profile)",color=Dim,fontSize=12.sp)}
  Button(onClick=onCheck,enabled=!checking,modifier=Modifier.pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
   shape=RoundedCornerShape(18.dp)){
   Text(if(checking)"Checking…" else "Check now",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}

@Composable fun AutoUpdateRow(autoUpdate:Boolean,onAutoUpdate:(Boolean)->Unit){
 Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text("Auto-update",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    Text("When on, R2 Store checks on launch (background check: "+
     intervalLabel(updateIntervalState.value)+") and downloads updates one by one.",
     color=Dim,fontSize=12.sp)}
   Switch(checked=autoUpdate,onCheckedChange=onAutoUpdate,
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,checkedTrackColor=Green))}
  Text("Android does not allow silent installs, so after the download and automatic safety check, Android opens its install screen and you confirm there. You do not need to tap Install again in R2 Store.",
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
  Text("Downloaded APK files kept by R2 Store, including .part partial downloads kept for resume. Deleting a .part file removes the resume point, so that download starts again from zero. Deleting files does not uninstall any app; the app can be downloaded again.",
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
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Icon(if(playing)Icons.Filled.Pause else Icons.Filled.PlayArrow,
     if(playing)"Pause" else "Play",modifier=Modifier.size(18.dp))
    Text(if(playing)"  Pause" else "  Play preview",fontWeight=FontWeight.SemiBold)}}}}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun UpdatesScreen(updates:List<StoreApp>,onOpen:(StoreApp)->Unit,
 onUpdate:(StoreApp)->Unit,downloads:Map<String,Dl>,
 checking:Boolean,lastChecked:Long,offline:Boolean=false,
 wishlist:Set<String> = emptySet(),onWish:(StoreApp)->Unit={},
 localCounts:Map<String,Int> = emptyMap(),autoUpdate:Boolean=false,
 onAutoUpdate:(Boolean)->Unit={},onUpdateAll:()->Unit={},
 queuedApps:List<StoreApp> = emptyList(),onCancelQueued:(StoreApp)->Unit={},
 storeUpdate:Boolean=false,storeVn:String="",onSelfUpdate:()->Unit={},
 selfDl:Dl=Dl.Idle,onOfflineInstall:(StoreApp,File)->Unit={_,_->},
 allApps:List<StoreApp> = emptyList(),onMoveQueued:(StoreApp,Int)->Unit={_,_->},
 onMoveQueuedTop:(StoreApp)->Unit={},
 installed:(StoreApp)->Int={-1},onCheck:()->Unit){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  stickyHeader{FixedTopBar()}
  item{Spacer(Modifier.height(6.dp));OfflineBanner(offline,false)
   if(storeUpdate)StoreUpdateBanner(storeVn,selfDl,onSelfUpdate)
   Text("Updates",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
   modifier=Modifier.padding(20.dp,10.dp,20.dp,4.dp));CheckRow(checking,lastChecked,onCheck)
   Text("Delta (partial) updates: not available. R2 Store downloads the full APK, because no patch files are published for these apps.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))
   UpdateSizeCard(updates)
   if(allApps.isNotEmpty())UpdateCalendarCard(allApps,onOpen)
   CatalogDateCard()
   AutoUpdateRow(autoUpdate,onAutoUpdate)
   NightScheduleCard()
   InstallDiagnosticsCard()
   DownloadedFilesCard(allApps,onOfflineInstall)
   UpdateHistoryCard()
   StoreChangelogCard()
   if(updates.size>1)Button(onClick=onUpdateAll,modifier=Modifier.padding(horizontal=20.dp,vertical=6.dp).pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Text("Update all (${updates.size})",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}
  if(updates.isEmpty())item{Column(Modifier.padding(20.dp)){
   Icon(Icons.Filled.CheckCircle,"ok",tint=Green,modifier=Modifier.size(40.dp))
   Text("All apps are up to date.",color=Dim,modifier=Modifier.padding(top=10.dp))}}
  itemsIndexed(updates){i,a->EnterAnim(i){
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onUpdate(a)},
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
     focusedBorderColor=Accent,unfocusedBorderColor=LineStrong))}
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
   ACCENTS.forEach{(name,color)->
    Column(horizontalAlignment=Alignment.CenterHorizontally){
     Box(Modifier.size(40.dp).clip(CircleShape).background(color)
      .border(if(colorDraft==name)3.dp else 1.dp,
       if(colorDraft==name)Ink else LineStrong,CircleShape)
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
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
   shape=RoundedCornerShape(18.dp)){
   Text("Save profile",fontWeight=FontWeight.SemiBold)}}}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun ProfileScreen(total:Int,updates:Int,checking:Boolean,lastChecked:Long,
 onCheck:()->Unit,onShareStore:()->Unit,offline:Boolean=false,fromCache:Boolean=false,
 accentName:String="Blue",onAccent:(String)->Unit={},onPublish:()->Unit={},
 onQr:()->Unit={},wishlistCount:Int=0,autoUpdate:Boolean=false,
 onAutoUpdate:(Boolean)->Unit={},wifiOnly:Boolean=false,
 onWifiOnly:(Boolean)->Unit={},pinEnabled:Boolean=false,
 onPinEnabled:(Boolean)->Unit={},storeUpdate:Boolean=false,
 storeVn:String="",onSelfUpdate:()->Unit={},selfDl:Dl=Dl.Idle,
 apps:List<StoreApp> = emptyList(),wishlist:Set<String> = emptySet(),
 onQueueApps:(List<StoreApp>)->Unit={},onRestoreWishlist:(Set<String>)->Unit={},
 recentsCount:Int=0,onClearRecents:()->Unit={},
 largeText:Boolean=false,onLargeText:(Boolean)->Unit={},
 highContrast:Boolean=false,onHighContrast:(Boolean)->Unit={},
 onOfflineInstall:(StoreApp,File)->Unit={_,_->},
 storePinEnabled:Boolean=false,onStorePinEnabled:(Boolean)->Unit={},
 onOpenApp:(StoreApp)->Unit={},onOpenDeveloper:()->Unit={},
 onReplayTour:()->Unit={},onResetSettings:()->Unit={}){
 var openSection by remember{mutableStateOf("")}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  stickyHeader{FixedTopBar()}
  item{Spacer(Modifier.height(6.dp));OfflineBanner(offline,fromCache)
  Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp,Line,RoundedCornerShape(24.dp)).padding(18.dp)){
   Box(Modifier.size(64.dp).clip(CircleShape)
    .background(Brush.linearGradient(listOf(profileColor(),Color(0xFFBF5AF2)))),
    contentAlignment=Alignment.Center){
    Text(profileInitial(),color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Bold)}
   Text(profileNameState.value,color=Ink,fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
   Text("Developer  •  $total apps published  •  $updates update(s) available",color=Dim,fontSize=14.sp)
   Spacer(Modifier.height(12.dp))
   Row{OutlinedButton(onClick=onShareStore,shape=RoundedCornerShape(20.dp)){
     Icon(Icons.Filled.Share,"Share",tint=Ink,modifier=Modifier.size(18.dp))
     Text("  Share R2 Store",color=Ink)}
    Spacer(Modifier.width(10.dp))
    OutlinedButton(onClick=onQr,shape=RoundedCornerShape(20.dp)){
     Icon(Icons.Filled.QrCode2,"QR code",tint=Ink,modifier=Modifier.size(18.dp))
     Text("  QR code",color=Ink)}}
   Spacer(Modifier.height(10.dp))
   val profCtx=LocalContext.current
   OutlinedButton(onClick={shareCardImage(profCtx,"R2 Store",
      "Apps by Gyan — direct downloads","v"+STORE_VN,"",STORE_LINK,"R2",
      listOf(0xFF0A2A5E.toInt(),0xFF0A84FF.toInt()))},
    shape=RoundedCornerShape(20.dp)){
    Icon(Icons.Filled.Image,"Share card image",tint=Ink,modifier=Modifier.size(18.dp))
    Text("  Share card image",color=Ink)}}}
  item{CheckRow(checking,lastChecked,onCheck)}
  if(storeUpdate)item{StoreUpdateBanner(storeVn,selfDl,onSelfUpdate)}
  item{AppearanceCard()}
  item{ProfileSection("Downloads & updates","Update checks, notifications and storage",
   openSection=="Downloads & updates"){openSection=
    if(openSection=="Downloads & updates")"" else "Downloads & updates"}}
  if(openSection=="Downloads & updates"){
   item{UpdateIntervalCard()}
   item{NotificationPrefsCard()}
   item{WishlistReminderCard(apps,wishlist)}
   item{HistorySearchCard()}
   item{HealthCheckCard(apps,onOpenApp)}
   item{DownloadCalendarCard()}
   item{IconBadgeCard(updates)}
   item{CatalogDateCard()}
   item{DownloadedFilesCard(apps,onOfflineInstall)}
   item{UpdateHistoryCard()}
   item{NightScheduleCard()}
   item{DownloadSettingsCard(wifiOnly,onWifiOnly)}
   item{DailyLimitCard()}
   item{AutoUpdateRow(autoUpdate,onAutoUpdate)}
   item{StorageCleaner()}
  }
  item{ProfileSection("Library & tools","Widgets, wishlist, sizes and personalisation",
   openSection=="Library & tools"){openSection=
    if(openSection=="Library & tools")"" else "Library & tools"}}
  if(openSection=="Library & tools"){
   item{QrScanCard(apps,onOpenApp)}
   item{FontSizeCard()}
   item{QuickWidgetCard()}
   item{SearchWidgetCard()}
   item{FavouriteDevCard(apps)}
   item{InstalledSizeGraphCard(apps)}
   item{SizeCompareCard(apps,onOpenApp)}
   item{AccessibilityCard(largeText,onLargeText,highContrast,onHighContrast)}
   item{SearchHistoryCard(recentsCount,onClearRecents)}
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
           if(accentName==name)Ink else LineStrong,CircleShape)
          .pressScale().clickable{onAccent(name)},contentAlignment=Alignment.Center){
          if(accentName==name)Icon(Icons.Filled.Check,name,tint=Color.Black,
           modifier=Modifier.size(20.dp))}
         Text(name,color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=4.dp))}}}}}
   item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
       .background(Card).padding(20.dp)){
      Text("Wishlist",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
      Text("$wishlistCount app(s) saved. Open Apps, then Wishlist, to see them.",color=Dim,fontSize=13.sp)}}
   item{SpeedTestCard()}
   item{BatterySaverCard()}
   item{IconPackCard(apps)}
   item{StatisticsCard(apps,wishlistCount)}
   item{MultiDeviceCard(apps,onQueueApps)}
  }
  item{ProfileSection("Privacy & security","PIN locks, backup, backend and cache",
   openSection=="Privacy & security"){openSection=
    if(openSection=="Privacy & security")"" else "Privacy & security"}}
  if(openSection=="Privacy & security"){
   item{StorePinCard(storePinEnabled,onStorePinEnabled)}
   item{BackupCard(apps,wishlist,onQueueApps,onRestoreWishlist)}
   item{ParentalPinCard(pinEnabled,onPinEnabled)}
   item{NotificationsCard()}
   item{SupabaseSetupCard()}
   item{CrashReportCard()}
   item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
       .background(Card).padding(20.dp)){
      Text("Reviews & downloads backend",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
      Text(backendStatusText(),color=Dim,fontSize=13.sp)}}
   item{ClearCacheCard()}
   item{ResetSettingsCard(onResetSettings)}
  }
  item{ProfileSection("Developer","Publish new apps and updates to R2 Store",
   openSection=="Developer"){openSection=
    if(openSection=="Developer")"" else "Developer"}}
  if(openSection=="Developer"){
   item{LocalProfileCard()}
   item{DeveloperEntryCard(onOpenDeveloper)}
   item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
       .background(Card).padding(20.dp)){
      Text("Developer publish panel",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
      Text("New app or update? Upload the APK to its GitHub release, then add or bump its entry in catalog.json (Rout-Pro/r2-store). Every R2 Store then shows the new app or update automatically — update banner, Updates tab and notification. No password or token is asked for or stored.",
       color=Dim,fontSize=13.sp)
      Spacer(Modifier.height(12.dp))
      Button(onClick=onPublish,modifier=Modifier.pressScale(),
       colors=ButtonDefaults.buttonColors(containerColor=Accent,contentColor=Color.Black),
       shape=RoundedCornerShape(20.dp)){
       Text("Open publish panel",fontWeight=FontWeight.SemiBold)}}}
   item{AppRequestCard()}
   item{BetaChannelCard(apps)}
  }
  item{ProfileSection("Help & about","Help, feedback, changelog and legal",
   openSection=="Help & about"){openSection=
    if(openSection=="Help & about")"" else "Help & about"}}
  if(openSection=="Help & about"){
   item{HelpCard()}
   item{FeedbackCard()}
   item{StoreChangelogCard()}
   item{AboutCard(apps)}
   item{SupportLegalCard()}
   item{Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
       .background(Card).padding(20.dp)){
      Row(verticalAlignment=Alignment.CenterVertically){
       Icon(Icons.Filled.Explore,"App tour",tint=Accent,modifier=Modifier.size(20.dp))
       Text("  App tour",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
      Text("Replay the first-run guide: dock, installs, safety check, updates and Profile tools.",
       color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
      Spacer(Modifier.height(12.dp))
      Button(onClick=onReplayTour,modifier=Modifier.pressScale(),
       colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
       shape=RoundedCornerShape(18.dp)){
       Text("Replay tour",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}
  }
  item{Column(Modifier.padding(horizontal=20.dp,vertical=10.dp)){
     AnimatedDeveloperCredit()
     Text("R2 Store v"+STORE_VN+"  •  Apps by Gyan",color=Dim,fontSize=12.sp,
      modifier=Modifier.padding(top=4.dp))}}}}

@Composable fun DetailScreen(a:StoreApp,installed:Int,dl:Dl,onBack:()->Unit,onAction:()->Unit,onShare:()->Unit,
 wished:Boolean=false,onWish:()->Unit={},local:Int=0,onQr:()->Unit={},
 related:List<StoreApp> = emptyList(),onOpenRelated:(StoreApp)->Unit={},
 installedOf:(StoreApp)->Int={-1},downloadsMap:Map<String,Dl> = emptyMap(),
 onActionApp:(StoreApp)->Unit={},wishlistSet:Set<String> = emptySet(),
 onWishApp:(StoreApp)->Unit={},localCountsMap:Map<String,Int> = emptyMap(),
 onBetaAction:(StoreApp)->Unit={},onDeveloper:()->Unit={},
 onTag:(String)->Unit={}){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var myRating by remember(a.id){mutableStateOf(prefs.getInt("rating_"+a.id,0))}
 var myReview by remember(a.id){mutableStateOf((prefs.getString("review_"+a.id,"")?:""))}
 var reviewDraft by remember(a.id){mutableStateOf(myReview)}
 var viewerIndex by remember{mutableStateOf<Int?>(null)}
 var showSafetyInfo by remember(a.id){mutableStateOf(false)}
 var showVerifiedInfo by remember(a.id){mutableStateOf(false)}
 val trailerImages=(listOf(a.banner)+a.shots).filter{it.isNotBlank()}
 val scope=rememberCoroutineScope()
 var aggText by remember(a.id){mutableStateOf("")}
 LaunchedEffect(a.id){if(backendReady()){
  val agg=withContext(Dispatchers.IO){backendFetchAggregates(a.id)}
  if(agg!=null)aggText="Server rating: "+agg.optDouble("rating",0.0)+
   "  •  Server downloads: "+agg.optLong("downloads",0)}}
 if(viewerIndex!=null)ScreenshotViewer(trailerImages,viewerIndex!!){viewerIndex=null}
 if(showVerifiedInfo)VerifiedInfoDialog(a){showVerifiedInfo=false}
 BackHandler(enabled=showSafetyInfo){showSafetyInfo=false}
 if(showSafetyInfo){SafetyInfoPage(a,installed,dl,{showSafetyInfo=false},
  {onBetaAction(a)});return}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=40.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Text(a.name,color=Ink,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
    Spacer(Modifier.weight(1f))
    IconButton(onClick=onQr){Icon(Icons.Filled.QrCode2,"QR code",tint=Ink)}
    IconButton(onClick=onShare){Icon(Icons.Filled.Share,"Share",tint=Ink)}}
   if(a.banner.isNotBlank())
    Box(Modifier.fillMaxWidth().padding(horizontal=20.dp)
     .aspectRatio(1200f/630f)
     .clip(RoundedCornerShape(22.dp)).border(1.dp,Line,RoundedCornerShape(22.dp))
     .pressScale().clickable{viewerIndex=0}){
     RemoteImage(a.banner,Modifier.fillMaxSize().background(Color.Black),
      ContentScale.Fit)
     Row(Modifier.align(Alignment.BottomEnd).padding(10.dp)
      .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha=0.65f))
      .padding(horizontal=10.dp,vertical=5.dp),
      verticalAlignment=Alignment.CenterVertically){
      Icon(Icons.Filled.Fullscreen,"Open fullscreen",tint=Color.White,
       modifier=Modifier.size(18.dp))
      Text("  Trailer",color=Color.White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}
   Column(Modifier.padding(horizontal=20.dp)){
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment=Alignment.CenterVertically){AppIcon(a,64)
     Spacer(Modifier.width(14.dp))
     Column(Modifier.weight(1f)){
      Row(verticalAlignment=Alignment.CenterVertically){
       Text(a.name,color=Ink,fontSize=22.sp,fontWeight=FontWeight.Bold,
        maxLines=1,overflow=TextOverflow.Ellipsis,
        modifier=Modifier.weight(1f,false))
       HeartButton(wished,onWish)}
      Text(a.sub,color=Dim,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
      Row(verticalAlignment=Alignment.CenterVertically){
       Text("by ${a.dev}",color=Accent,fontSize=13.sp,
        modifier=Modifier.clickable{onDeveloper()})
       Spacer(Modifier.width(8.dp));FreeBadge(a)
       if(a.devVerified){Spacer(Modifier.width(8.dp));VerifiedBadge(compact=true)
        Text(" Verified",color=Accent,fontSize=12.sp,maxLines=1,softWrap=false)
        IconButton(onClick={showVerifiedInfo=true},
         modifier=Modifier.size(30.dp)){
         Icon(Icons.Filled.Info,"About verified developer",tint=Dim,
          modifier=Modifier.size(16.dp))}}
       if(a.dev=="Gyan"){
        IconButton(onClick={val on=!favDevState.value;favDevState.value=on
          prefs.edit().putBoolean("favDev_Gyan",on).apply()
          Toast.makeText(ctx,if(on)"Gyan is now your favourite developer"
           else "Favourite developer removed",Toast.LENGTH_SHORT).show()},
         modifier=Modifier.size(30.dp)){
         Icon(if(favDevState.value)Icons.Filled.Star else Icons.Filled.StarBorder,
          "Favourite developer",
          tint=if(favDevState.value)Color(0xFFFFD60A) else Dim,
          modifier=Modifier.size(18.dp))}}}}}
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).border(1.dp,Line,RoundedCornerShape(18.dp)).padding(horizontal=14.dp,vertical=12.dp),
     horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Rating",if(myRating>0)"★ $myRating (yours)" else ratingText(a))
     Stat("Downloads",downloadsText(a,local))
     Stat("Size",fmtSize(a.sizeBytes));Stat("Version",a.versionName)}
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
     .border(1.dp,Line,RoundedCornerShape(18.dp))
     .padding(horizontal=14.dp,vertical=12.dp),
     horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Category",a.cat);Stat("Age rating",a.ageRating)
     Stat("Status",when{installed<0->"Not installed"
      installed<a.versionCode->"Update available";else->"Installed"})}
    Spacer(Modifier.height(16.dp))
    PrimaryInstallArea(a,installed,dl,onAction)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()),
     horizontalArrangement=Arrangement.spacedBy(8.dp)){
     SmallAction(Icons.Filled.SupportAgent,"Support"){
      openSupport(ctx,a.supportUrl)}
     SmallAction(Icons.Filled.Share,"Share"){onShare()}
     SmallAction(Icons.Filled.Image,"Share card"){
      val cols=colorsFor(a)
      shareCardImage(ctx,a.name,a.sub+"  •  by "+a.dev,a.versionName,
       fmtSize(a.sizeBytes),STORE_LINK,
       a.name.trim().firstOrNull()?.uppercase()?:"R",
       listOf(android.graphics.Color.argb(255,
         (cols[0].red*255).toInt(),(cols[0].green*255).toInt(),
         (cols[0].blue*255).toInt()),
        android.graphics.Color.argb(255,
         (cols[1].red*255).toInt(),(cols[1].green*255).toInt(),
         (cols[1].blue*255).toInt())))}
     SmallAction(Icons.Filled.CardGiftcard,"Gift this app",
      Color(0xFFFF375F)){
      val cols=colorsFor(a)
      shareCardImage(ctx,a.name,
       "A gift for you  •  "+a.sub+"  •  by "+a.dev,
       a.versionName,fmtSize(a.sizeBytes),STORE_LINK+"#app="+a.id,
       a.name.trim().firstOrNull()?.uppercase()?:"R",
       listOf(android.graphics.Color.argb(255,
         (cols[0].red*255).toInt(),(cols[0].green*255).toInt(),
         (cols[0].blue*255).toInt()),
        android.graphics.Color.argb(255,
         (cols[1].red*255).toInt(),(cols[1].green*255).toInt(),
         (cols[1].blue*255).toInt())))}}
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
     .background(Card).border(1.dp,Line,RoundedCornerShape(18.dp))
     .clickable{showSafetyInfo=true}.padding(15.dp),
     verticalAlignment=Alignment.CenterVertically){
     Icon(Icons.Filled.VerifiedUser,"Safety & permissions",tint=Green,
      modifier=Modifier.size(20.dp))
     Column(Modifier.weight(1f).padding(start=10.dp)){
      Text("Safety & permissions",color=Ink,
       fontWeight=FontWeight.SemiBold,fontSize=14.sp)
      Text("Safety check, permissions, data safety and compatibility",
       color=Dim,fontSize=12.sp)}
     Icon(Icons.Filled.KeyboardArrowRight,"Open",tint=Dim,
      modifier=Modifier.size(22.dp))}}}
  if(a.shots.isNotEmpty())item{
   Text("Screenshots",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,22.dp,20.dp,8.dp))
   if(a.shotsNote.isNotBlank())Text(a.shotsNote,color=Dim,fontSize=12.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=2.dp))
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp),
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    itemsIndexed(a.shots){i,s->RemoteImage(s,Modifier.width(150.dp).height(280.dp)
     .clip(RoundedCornerShape(20.dp)).pressScale()
     .clickable{viewerIndex=i+(if(a.banner.isNotBlank())1 else 0)})}}
   Text("Tap a screenshot to view fullscreen. Pinch to zoom, double-tap to reset, swipe for more.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=6.dp))}
  item{TagsSection(a,onTag)}
  if(a.whatsNew.isNotBlank())item{Column(Modifier.padding(horizontal=20.dp)){
    Text("What's new",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=20.dp,bottom=6.dp))
    Text(a.whatsNew,color=Dim,fontSize=14.sp)}}
  if(a.videoUrl.isNotBlank())item{Column(Modifier.padding(horizontal=20.dp)){
    Text("Video preview",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=22.dp,bottom=8.dp))
    VideoPreview(a.videoUrl)}}
  item{Column(Modifier.padding(horizontal=20.dp)){
    Text("About",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=22.dp,bottom=6.dp))
    Text(a.about,color=Dim,fontSize=14.sp)
    if(a.history.isNotEmpty()){
     Text("Version history",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
      modifier=Modifier.padding(top=20.dp,bottom=8.dp))
     a.history.forEach{h->
      Column(Modifier.fillMaxWidth().padding(vertical=4.dp).clip(RoundedCornerShape(18.dp))
       .background(Card).padding(14.dp)){
       Row{Text(h.version,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
        Spacer(Modifier.weight(1f));Text(h.date,color=Dim,fontSize=12.sp)}
       Text(h.notes,color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))}}}
    Text("Rate this app",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=22.dp,bottom=4.dp))
    if(installed<0)Text("Install "+a.name+" first — you can rate it "+
     "here after installing. Store rating: "+ratingText(a)+".",
     color=Dim,fontSize=13.sp)
    else{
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
      focusedBorderColor=Accent,unfocusedBorderColor=LineStrong))
    Spacer(Modifier.height(10.dp))
    Row{Button(onClick={myReview=reviewDraft.trim()
       prefs.edit().putString("review_"+a.id,myReview).apply()
       if(backendReady())scope.launch(Dispatchers.IO){
        val ok=backendPostRating(a.id,myRating,myReview)
        withContext(Dispatchers.Main){Toast.makeText(ctx,
         if(ok)"Review sent to server" else "Could not reach reviews server; saved on device",
         Toast.LENGTH_SHORT).show()}}
       else Toast.makeText(ctx,"Review saved on this device",Toast.LENGTH_SHORT).show()},
      colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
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
    }
    Text("Package: ${a.pkg}",color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=20.dp))}}
  if(related.isNotEmpty())item{
   Text("Related apps",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,22.dp,20.dp,8.dp))
   val pairs=related.chunked(2)
   LazyRow(contentPadding=PaddingValues(horizontal=20.dp),
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    items(pairs){pair->
     Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
      pair.forEach{r->
       RelatedSmallCard(r,installedOf(r),downloadsMap[r.id]?:Dl.Idle,
        {onOpenRelated(r)},{onActionApp(r)})}}}}
   Text("Swipe left for more apps by Gyan.",color=Dim,fontSize=12.sp,
    modifier=Modifier.padding(horizontal=20.dp,vertical=8.dp))}}}

@Composable fun Stat(label:String,value:String){Column(horizontalAlignment=Alignment.CenterHorizontally){
 Text(value,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
 Text(label,color=Dim,fontSize=11.sp)}}

@Composable fun QrDialog(title:String,text:String,onClose:()->Unit){
 val ctx=LocalContext.current
 val bmp=remember(text){try{qrBitmap(text)}catch(e:Exception){null}}
 Dialog(onDismissRequest=onClose){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)
   .border(1.dp,Line,RoundedCornerShape(26.dp)).padding(22.dp),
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
     colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
     shape=RoundedCornerShape(18.dp)){Text("Share",fontWeight=FontWeight.SemiBold)}
    Spacer(Modifier.width(10.dp))
    TextButton(onClick=onClose){Text("Close",color=Ink)}}}}}

@Composable fun SafetyDialog(a:StoreApp,file:File,onCancel:()->Unit,onInstall:()->Unit){
 var safety by remember(file){mutableStateOf<Safety?>(null)}
 var safetyError by remember(file){mutableStateOf("")}
 var overrideOk by remember(file){mutableStateOf(false)}
 val ctx=LocalContext.current
 LaunchedEffect(file,ctx){if(safety==null&&safetyError.isBlank()){
  val r=withContext(Dispatchers.IO){
   try{safetyCheck(ctx,a,file)}catch(e:Exception){null}}
  if(r==null)safetyError="The downloaded file could not be checked. "+
   "It may have been deleted or is damaged. Cancel and download again."
  else safety=r}}
 Dialog(onDismissRequest=onCancel){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)
   .border(1.dp,Line,RoundedCornerShape(26.dp)).padding(22.dp)
   .verticalScroll(rememberScrollState())){
   Row(verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Filled.VerifiedUser,"Safety check",tint=Green,modifier=Modifier.size(26.dp))
    Text("  Safety check",color=Ink,fontSize=19.sp,fontWeight=FontWeight.Bold)}
   Text("${a.name} ${a.versionName} is downloaded, but the automatic safety check did not pass, so the install was stopped. Details below.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=8.dp))
   val sf=safety
   if(safetyError.isNotBlank())Text(safetyError,color=Color(0xFFFF453A),
    fontSize=13.sp)
   else if(sf==null)Row(verticalAlignment=Alignment.CenterVertically){
    CircularProgressIndicator(color=Accent,modifier=Modifier.size(20.dp))
    Text("  Checking file size, SHA-256 and signature…",color=Dim,fontSize=13.sp)}
   else{
    val pkgOk=sf.pkg==a.pkg
    val verOk=if(sf.versionCode>0&&a.versionCode>0)sf.versionCode==a.versionCode
     else sf.version.removePrefix("v")==a.versionName.removePrefix("v")
    val passed=safetyPassed(a,sf)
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
    SafetyLine("Package in file",sf.pkg+if(pkgOk)" — match" else " — MISMATCH, expected "+a.pkg)
    SafetyLine("Version in file",sf.version+" (versionCode "+sf.versionCode+")"+if(verOk)" — match" else " — MISMATCH, expected "+a.versionName+" (versionCode "+a.versionCode+")")
    SafetyLine("Signing certificate SHA-256",sf.signer)
    if(sf.signerMismatch)Text(
     "Signature mismatch: the installed copy of "+a.name+" was signed "+
     "with a different key, so Android cannot update it in place. "+
     "Uninstall the old "+a.name+" once (its app data will be removed), "+
     "then install this version. Installing over the top will fail.",
     color=Color(0xFFFF453A),fontSize=13.sp,
     fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=6.dp))
    Spacer(Modifier.height(8.dp))
    Text("Permissions this app asks for (read from the downloaded APK)",
     color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
    if(sf.permissions.isEmpty())
     Text("No permissions found in this APK, or the list could not be read.",
      color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))
    else permissionLines(sf.permissions).forEach{line->
     Text("•  "+line,color=Ink,fontSize=13.sp,modifier=Modifier.padding(top=3.dp))}
    if(sf.permissions.isNotEmpty())Text(
     sf.permissions.size.toString()+" permission(s) in the APK: "+
      sf.permissions.joinToString(", "),
     color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=6.dp))
    Text("Android will still show its own install confirmation. If the package or version above is not what you expected, cancel.",
     color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
    if(!passed)Row(verticalAlignment=Alignment.CenterVertically,
     modifier=Modifier.padding(top=10.dp)){
     Checkbox(checked=overrideOk,onCheckedChange={overrideOk=it})
     Text("I understand this check did not pass and I still want to install.",
      color=Ink,fontSize=13.sp,modifier=Modifier.weight(1f))}}
   Spacer(Modifier.height(16.dp))
   Row{
    OutlinedButton(onClick=onCancel,shape=RoundedCornerShape(18.dp)){
     Text("Cancel",color=Ink)}
    Spacer(Modifier.width(10.dp))
    Button(onClick=onInstall,enabled=safety!=null&&
     (safetyPassed(a,safety!!)||overrideOk),
     colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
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
    focusedBorderColor=Accent,unfocusedBorderColor=LineStrong))}}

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
 var permissions by remember{mutableStateOf("")}
 var ageRating by remember{mutableStateOf("Everyone")}
 var dsCollected by remember{mutableStateOf("")}
 var dsShared by remember{mutableStateOf("")}
 var dsNote by remember{mutableStateOf("")}
 var languages by remember{mutableStateOf("English")}
 var tags by remember{mutableStateOf("")}
 var minSdk by remember{mutableStateOf("26")}
 var archs by remember{mutableStateOf("arm64-v8a")}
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
  val permArr=JSONArray();permissions.split(",").map{it.trim()}
   .filter{it.isNotBlank()}.forEach{permArr.put(it)}
  if(permArr.length()>0)o.put("permissions",permArr)
  o.put("ageRating",ageRating.trim().ifBlank{"Everyone"})
  val ds=JSONObject();ds.put("collected",dsCollected.trim())
  ds.put("shared",dsShared.trim());ds.put("note",dsNote.trim())
  o.put("dataSafety",ds)
  val langArr=JSONArray();languages.split(",").map{it.trim()}
   .filter{it.isNotBlank()}.forEach{langArr.put(it)}
  o.put("languages",langArr)
  val tagArr=JSONArray();tags.split(",").map{it.trim().lowercase()}
   .filter{it.isNotBlank()}.distinct().forEach{tagArr.put(it)}
  o.put("tags",tagArr)
  o.put("minSdk",minSdk.toIntOrNull()?:0)
  val archArr=JSONArray();archs.split(",").map{it.trim()}
   .filter{it.isNotBlank()}.forEach{archArr.put(it)}
  o.put("architectures",archArr)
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
    PublishField("Age rating",ageRating,{ageRating=it},
     "Developer-declared, for example Everyone, Teen or Mature 17+")
    PublishField("Data safety: data collected",dsCollected,{dsCollected=it},
     "Developer-declared. What the app collects, or that everything stays on the phone. Shown on the app page.",
     singleLine=false)
    PublishField("Data safety: data shared",dsShared,{dsShared=it},
     "Developer-declared. What is shared and with whom, or that nothing is shared.",
     singleLine=false)
    PublishField("Data safety: note",dsNote,{dsNote=it},
     "Optional extra note for the Data safety section.",singleLine=false)
    PublishField("Languages",languages,{languages=it},
     "Comma-separated, for example English, Hindi (voice)")
    PublishField("Tags",tags,{tags=it},
     "Comma-separated search tags, for example voice, assistant, ai. Search matches tags and they show as tappable chips on the app page.")
    Row{Box(Modifier.weight(1f)){PublishField("Minimum Android API",minSdk,{minSdk=it},
      "26 = Android 8.0, 28 = Android 9, 24 = Android 7.0")}
     Spacer(Modifier.width(12.dp))
     Box(Modifier.weight(1f)){PublishField("Architectures",archs,{archs=it},
      "Comma-separated, for example arm64-v8a or universal")}}
    PublishField("Permissions",permissions,{permissions=it},
     "Optional comma-separated Android permissions, for example android.permission.INTERNET, android.permission.CAMERA. Shown on the app page; the safety check also reads the real list from the APK.",
     singleLine=false)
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
       colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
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
    Text("You are on v$STORE_VN. Tap Update: it downloads, checks itself automatically and opens the install screen. No second tap needed.",
     color=Dim,fontSize=12.sp)}}
  Spacer(Modifier.height(10.dp))
  val label=when(selfDl){is Dl.Running->"Downloading ${selfDl.pct}%"
   is Dl.Queued->"Waiting…";is Dl.Done->"Install update"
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
    Text("When on, app downloads and updates are blocked on mobile data and only run on Wi-Fi, so your mobile data is not used. Saved on this device. Interrupted downloads keep a partial file and resume where the server allows it (HTTP Range); if the server ignores the resume request, that download restarts from the beginning.",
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
   focusedBorderColor=Accent,unfocusedBorderColor=LineStrong))}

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
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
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
 var attempts by remember{mutableStateOf(0)}
 Dialog(onDismissRequest=onCancel){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)
   .border(1.dp,Line,RoundedCornerShape(26.dp)).padding(22.dp)){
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
      if(attempts>=5)error="Too many wrong attempts. Cancel and try again later."
      else if(salt.isNotBlank()&&pinHash(salt,pin)==hash)onOk()
      else{attempts++;error="Wrong PIN. Install blocked. Attempt "+attempts+" of 5.";pin=""}},
     colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
     shape=RoundedCornerShape(18.dp)){
     Text("Unlock & install",fontWeight=FontWeight.SemiBold)}}}}}

@Composable fun NotificationsCard(){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Text("New app & update notifications",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
  Text("R2 Store checks the catalog in the background ("+
   intervalLabel(updateIntervalState.value)+", change it in Profile) and notifies you when a new app is added, an app gets a new version, or R2 Store itself has an update. Which of these you get is set in Notification preferences above. Tapping a notification opens Updates. The home-screen widget (long-press your home screen, Widgets, R2 Store) shows the update count and also opens Updates. This works locally with no server.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Text("Instant server push (Firebase Cloud Messaging): NOT CONFIGURED. No Firebase project or push server exists yet, so notifications arrive on the background-check schedule above, not instantly.",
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
    focusedBorderColor=Accent,unfocusedBorderColor=LineStrong))
  OutlinedTextField(value=key,onValueChange={key=it.trim()},singleLine=true,
   label={Text("Publishable anon key",color=Dim)},
   visualTransformation=PasswordVisualTransformation(),
   modifier=Modifier.fillMaxWidth().padding(vertical=5.dp),
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
    focusedBorderColor=Accent,unfocusedBorderColor=LineStrong))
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
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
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
      .border(1.dp,Line,RoundedCornerShape(22.dp)).padding(16.dp)){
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

// ---- v1.5.0 additions ----
@Composable fun BackupCard(apps:List<StoreApp>,wishlist:Set<String>,
 onQueueApps:(List<StoreApp>)->Unit,onRestoreWishlist:(Set<String>)->Unit){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var importText by remember{mutableStateOf("")}
 var result by remember{mutableStateOf("")}
 var missing by remember{mutableStateOf<List<StoreApp>>(emptyList())}
 fun exportJson():String{
  val root=JSONObject()
  root.put("type","r2store-backup");root.put("version",2)
  root.put("exportedAt",SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ENGLISH)
   .format(Date()))
  root.put("profileName",profileNameState.value)
  val installed=JSONArray()
  apps.forEach{a->val vc=installedVcOf(ctx,a.pkg)
   if(vc>=0){val o=JSONObject();o.put("id",a.id);o.put("name",a.name)
    o.put("package",a.pkg);o.put("installedVersionCode",vc)
    o.put("catalogVersionName",a.versionName);installed.put(o)}}
  root.put("installed",installed)
  val wish=JSONArray();wishlist.sorted().forEach{wish.put(it)}
  root.put("wishlist",wish)
  // Settings export: explicit allowlist only. PIN hashes, PIN salts,
  // Supabase URL/key and any other secret are never exported.
  val set=JSONObject()
  set.put("accent",prefs.getString("accent","Blue"))
  set.put("profileName",profileNameState.value)
  set.put("profileColor",profileColorState.value)
  set.put("iconPack",iconPackState.value)
  set.put("largeText",prefs.getBoolean("largeText",false))
  set.put("highContrast",prefs.getBoolean("highContrast",false))
  set.put("wifiOnly",prefs.getBoolean("wifiOnly",false))
  set.put("autoUpdate",prefs.getBoolean("autoUpdate",false))
  set.put("batterySaver",batterySaverState.value)
  set.put("themeMode",themeModeState.value)
  set.put("perfMode",perfModeState.value)
  set.put("betaChannel",betaChannelState.value)
  set.put("favDev_Gyan",favDevState.value)
  set.put("nightWifi",prefs.getBoolean("nightWifi",false))
  set.put("fontSize",fontSizeNameState.value)
  set.put("updateInterval",updateIntervalState.value)
  NOTIF_TYPES.forEach{(k,_,_)->set.put(k,prefs.getBoolean(k,true))}
  set.put("recents",prefs.getString("recents",""))
  root.put("settings",set)
  val notes=JSONObject();val ratings=JSONObject();val reviews=JSONObject()
  apps.forEach{a->
   prefs.getString("note_"+a.id,"")?.takeIf{it.isNotBlank()}
    ?.let{notes.put(a.id,it)}
   val r=prefs.getInt("rating_"+a.id,0);if(r>0)ratings.put(a.id,r)
   prefs.getString("review_"+a.id,"")?.takeIf{it.isNotBlank()}
    ?.let{reviews.put(a.id,it)}}
  root.put("notes",notes);root.put("ratings",ratings);root.put("reviews",reviews)
  return root.toString(1)}
 fun doImport(text:String){
  try{val root=JSONObject(text.trim())
   if(root.optString("type")!="r2store-backup"&&!root.has("installed"))
    throw Exception("This does not look like an R2 Store backup file.")
   val ids=mutableSetOf<String>()
   val inst=root.optJSONArray("installed")
   if(inst!=null)for(i in 0 until inst.length()){
    val o=inst.optJSONObject(i)
    val id=o?.optString("id")?:""
    if(id.isNotBlank())ids+=id}
   val wishIds=mutableSetOf<String>()
   val wish=root.optJSONArray("wishlist")
   if(wish!=null)for(i in 0 until wish.length()){
    val id=wish.optString(i);if(id.isNotBlank())wishIds+=id}
   val catalogIds=apps.map{it.id}.toSet()
   val unknown=(ids+wishIds).filter{it !in catalogIds}
   missing=apps.filter{it.id in ids&&installedVcOf(ctx,it.pkg)<it.versionCode}
   val restoredWish=wishIds.filter{it in catalogIds}.toSet()
   if(restoredWish.isNotEmpty())onRestoreWishlist(restoredWish)
   // Restore settings (allowlist; secrets are never in the file).
   var settingsNote=""
   val set=root.optJSONObject("settings")
   if(set!=null){val ed=prefs.edit()
    fun putS(k:String){if(set.has(k)&&!set.isNull(k))
     ed.putString(k,set.optString(k))}
    fun putB(k:String){if(set.has(k))ed.putBoolean(k,set.optBoolean(k))}
    listOf("accent","profileName","profileColor","iconPack","recents",
     "fontSize","updateInterval").forEach{putS(it)}
    listOf("largeText","highContrast","wifiOnly","autoUpdate",
     "batterySaver","betaChannel","favDev_Gyan","nightWifi").forEach{putB(it)}
    NOTIF_TYPES.forEach{(k,_,_)->putB(k)}
    ed.apply()
    ACCENTS.firstOrNull{it.first==set.optString("accent")}
     ?.let{accentState.value=it.second}
    if(set.optString("profileName").isNotBlank())
     profileNameState.value=set.optString("profileName")
    if(set.optString("profileColor").isNotBlank())
     profileColorState.value=set.optString("profileColor")
    if(set.optString("iconPack").isNotBlank())
     iconPackState.value=set.optString("iconPack")
    largeTextState.value=set.optBoolean("largeText",largeTextState.value)
    if(set.optString("fontSize").isNotBlank())
     setFontSize(ctx,set.optString("fontSize"))
    else if(set.has("largeText"))
     setFontSize(ctx,if(largeTextState.value)"Large" else "Default")
    if(set.optString("updateInterval").isNotBlank())
     applyUpdateInterval(ctx,set.optString("updateInterval"))
    NOTIF_TYPES.forEach{(k,_,_)->if(set.has(k))
     notifPrefsState[k]=set.optBoolean(k,true)}
    highContrastState.value=set.optBoolean("highContrast",highContrastState.value)
    batterySaverState.value=set.optBoolean("batterySaver",batterySaverState.value)
    betaChannelState.value=set.optBoolean("betaChannel",betaChannelState.value)
    favDevState.value=set.optBoolean("favDev_Gyan",favDevState.value)
    settingsNote=" Settings restored (theme, toggles, profile); "+
     "Wi-Fi-only and auto-update toggles apply fully after reopening R2 Store."}
   var notesRestored=0
   val notes=root.optJSONObject("notes")
   if(notes!=null){val ed=prefs.edit()
    notes.keys().forEach{id->if(id in catalogIds){
     ed.putString("note_"+id,notes.optString(id));notesRestored++}}
    ed.apply()}
   val ratings=root.optJSONObject("ratings")
   if(ratings!=null){val ed=prefs.edit()
    ratings.keys().forEach{id->if(id in catalogIds)
     ed.putInt("rating_"+id,ratings.optInt(id).coerceIn(0,5))}
    ed.apply()}
   val reviews=root.optJSONObject("reviews")
   if(reviews!=null){val ed=prefs.edit()
    reviews.keys().forEach{id->if(id in catalogIds)
     ed.putString("review_"+id,reviews.optString(id))}
    ed.apply()}
   val name=root.optString("profileName")
   result="Backup read"+(if(name.isNotBlank())" (profile: $name)" else "")+
    ": "+ids.size+" installed app(s) listed, "+
    restoredWish.size+" wishlist app(s) restored. "+
    (if(missing.isEmpty())"Nothing is missing: every listed app is installed and up to date here."
    else missing.size.toString()+" app(s) missing or out of date here: "+
     missing.joinToString(", "){it.name}+". Queue them below to install one by one.")+
    (if(unknown.isNotEmpty())" Not in the current catalog, so skipped: "+
     unknown.joinToString(", ")+"." else "")+
    settingsNote+
    (if(notesRestored>0)" "+notesRestored+" app note(s) restored." else "")
  }catch(e:Exception){
   missing=emptyList()
   result="Could not read that backup: "+(e.message?:"invalid JSON")+
    ". Paste the full backup JSON or pick the backup file."}}
 val saveLauncher=rememberLauncherForActivityResult(
  ActivityResultContracts.CreateDocument("application/json")){uri->
  if(uri!=null)try{ctx.contentResolver.openOutputStream(uri)?.use{
    it.write(exportJson().toByteArray())}
   Toast.makeText(ctx,"Backup file saved",Toast.LENGTH_SHORT).show()}
  catch(e:Exception){Toast.makeText(ctx,"Could not save backup file",
   Toast.LENGTH_SHORT).show()}}
 val openLauncher=rememberLauncherForActivityResult(
  ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null)try{val text=ctx.contentResolver.openInputStream(uri)
    ?.bufferedReader()?.readText()?:""
   importText=text;doImport(text)}
  catch(e:Exception){result="Could not read that file: "+(e.message?:"error")}}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Backup,"Backup",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Backup & settings export",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text("Export one JSON file with your store settings (theme accent, toggles, profile, icon pack), wishlist, app notes, ratings, reviews and installed catalog apps. Import it on another phone to restore everything and queue missing installs. The backup never contains PINs, PIN hashes, API keys, Supabase keys or account details.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(12.dp))
  Row{
   Button(onClick={saveLauncher.launch("r2store-settings-backup.json")},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Text("Save backup file",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   Spacer(Modifier.width(10.dp))
   OutlinedButton(onClick={try{
      val f=File(ctx.cacheDir,"r2store-settings-backup.json")
      f.writeText(exportJson())
      val uri=FileProvider.getUriForFile(ctx,"com.gyan.r2store.files",f)
      ctx.startActivity(Intent.createChooser(
       Intent(Intent.ACTION_SEND).setType("application/json")
        .putExtra(Intent.EXTRA_STREAM,uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
       "Share R2 Store settings backup"))
     }catch(e:Exception){Toast.makeText(ctx,
      "Could not share backup file: "+(e.message?:"error"),
      Toast.LENGTH_LONG).show()}},
    shape=RoundedCornerShape(18.dp)){
    Icon(Icons.Filled.Share,"Share backup file",tint=Ink,modifier=Modifier.size(16.dp))
    Text("  Share backup file",color=Ink,fontSize=13.sp)}}
  Spacer(Modifier.height(14.dp))
  Text("Restore from backup",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
  OutlinedTextField(value=importText,onValueChange={importText=it},
   placeholder={Text("Paste backup JSON here",color=Dim)},
   modifier=Modifier.fillMaxWidth().padding(top=8.dp),minLines=2,maxLines=5,
   colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
    focusedBorderColor=Accent,unfocusedBorderColor=LineStrong))
  Spacer(Modifier.height(10.dp))
  Row{
   Button(onClick={doImport(importText)},modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Text("Import pasted backup",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   Spacer(Modifier.width(10.dp))
   OutlinedButton(onClick={openLauncher.launch(arrayOf("application/json","text/plain","*/*"))},
    shape=RoundedCornerShape(18.dp)){
    Text("Import from file",color=Ink,fontSize=13.sp)}}
  if(result.isNotBlank())Text(result,color=Ink,fontSize=13.sp,
   modifier=Modifier.padding(top=10.dp))
  if(missing.isNotEmpty()){
   Spacer(Modifier.height(10.dp))
   Button(onClick={onQueueApps(missing)},modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Green,contentColor=Color.Black),
    shape=RoundedCornerShape(18.dp)){
    Text("Queue missing apps ("+missing.size+")",
     fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}}

@Composable fun AccessibilityCard(largeText:Boolean,onLargeText:(Boolean)->Unit,
 highContrast:Boolean,onHighContrast:(Boolean)->Unit){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Accessibility,"Accessibility",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Accessibility",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Spacer(Modifier.height(8.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text("Large text",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    Text("Makes text across R2 Store about 25% larger (same as Font size: Large in Profile), on top of your phone font size.",
     color=Dim,fontSize=13.sp)}
   Switch(checked=largeTextState.value,onCheckedChange=onLargeText,
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,checkedTrackColor=Green))}
  Spacer(Modifier.height(8.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text("High contrast",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
    Text("Brighter text and stronger card/glass contrast across R2 Store.",
     color=Dim,fontSize=13.sp)}
   Switch(checked=highContrast,onCheckedChange=onHighContrast,
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,checkedTrackColor=Green))}
  Text("Both settings are saved on this device and apply across the whole app.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}}

@Composable fun SearchHistoryCard(recentsCount:Int,onClearRecents:()->Unit){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.History,"Search history",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Search history",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text(if(recentsCount>0)recentsCount.toString()+
    " recent search(es) saved on this device. They appear as chips in Search."
   else "No recent searches saved. Searches you open from Search appear here as history.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(10.dp))
  OutlinedButton(onClick=onClearRecents,enabled=recentsCount>0,
   shape=RoundedCornerShape(18.dp)){
   Text("Clear search history",color=if(recentsCount>0)Ink else Dim,fontSize=13.sp)}}}

@Composable fun CrashReportCard(){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 var expanded by remember{mutableStateOf(false)}
 val log=remember(refresh){CrashLog.read(ctx)}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.BugReport,"Crash report",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Crash report",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text(if(log.isBlank())
    "No crashes recorded. If R2 Store ever crashes, a local log is saved on this phone so you can view or share it. Nothing is sent automatically."
   else "A crash log is saved on this phone only. Nothing has been sent anywhere. Review it before sharing: it includes the device model, Android version and the error details.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  if(log.isNotBlank()){
   Spacer(Modifier.height(10.dp))
   Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card2)
    .padding(12.dp)){
    Text(if(expanded)log.takeLast(8000) else log.takeLast(600),
     color=Dim,fontSize=11.sp)}
   Spacer(Modifier.height(10.dp))
   Row{
    OutlinedButton(onClick={expanded=!expanded},shape=RoundedCornerShape(18.dp)){
     Text(if(expanded)"Show less" else "View full log",color=Ink,fontSize=13.sp)}
    Spacer(Modifier.width(8.dp))
    OutlinedButton(onClick={ctx.startActivity(Intent.createChooser(
       Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT,log.takeLast(20000)),
       "Share R2 Store crash log"))},shape=RoundedCornerShape(18.dp)){
     Icon(Icons.Filled.Share,"Share crash log",tint=Ink,modifier=Modifier.size(16.dp))
     Text("  Share",color=Ink,fontSize=13.sp)}
    Spacer(Modifier.width(8.dp))
    TextButton(onClick={if(CrashLog.clear(ctx)){refresh++;expanded=false
      Toast.makeText(ctx,"Crash log deleted",Toast.LENGTH_SHORT).show()}}){
     Text("Delete",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}

// ---- v1.6.0 additions ----

// Free space on the volume that holds R2 Store files (StatFs, real value).
fun freeSpaceBytes(ctx:Context):Long=try{
 StatFs(ctx.filesDir.absolutePath).availableBytes}catch(e:Exception){0L}
fun totalSpaceBytes(ctx:Context):Long=try{
 StatFs(ctx.filesDir.absolutePath).totalBytes}catch(e:Exception){0L}

// Persistent update/download/install history log (on this device only).
object HistoryLog{
 data class Entry(val time:Long,val event:String,val app:String,
  val from:String,val to:String)
 fun add(ctx:Context,event:String,app:String,from:String,to:String){
  try{val prefs=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
   val old=prefs.getString("historyLog","")?:""
   val line=JSONObject().put("t",System.currentTimeMillis()).put("e",event)
    .put("a",app).put("f",from).put("to",to).toString()
   val lines=(listOf(line)+old.split("\n").filter{it.isNotBlank()}).take(100)
   prefs.edit().putString("historyLog",lines.joinToString("\n")).apply()
  }catch(e:Exception){}}
 fun read(ctx:Context):List<Entry>{
  val prefs=ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)
  val raw=prefs.getString("historyLog","")?:""
  return raw.split("\n").filter{it.isNotBlank()}.mapNotNull{line->
   try{val o=JSONObject(line);Entry(o.optLong("t"),o.optString("e"),
    o.optString("a"),o.optString("f"),o.optString("to"))}catch(e:Exception){null}}}
 fun clear(ctx:Context){
  ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE).edit()
   .remove("historyLog").apply()}}

@Composable fun UpdateHistoryCard(){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 val entries=remember(refresh){HistoryLog.read(ctx)}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.History,"Update history",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Update history",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text("Downloads, updates found and installs confirmed in R2 Store, saved "+
   "on this device only (latest 100). Android does not tell R2 Store whether "+
   "you finished or cancelled the system install screen, so \"Install "+
   "confirmed\" means you confirmed in the safety check.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(8.dp))
  if(entries.isEmpty())Text("No history yet. Downloads and updates will appear here.",
   color=Dim,fontSize=13.sp)
  else{
   entries.take(20).forEach{e->
    Column(Modifier.fillMaxWidth().padding(vertical=4.dp)
     .clip(RoundedCornerShape(16.dp)).background(Card2).padding(12.dp)){
     Row{Text(e.event+" — "+e.app,color=Ink,fontWeight=FontWeight.SemiBold,
       fontSize=13.sp,modifier=Modifier.weight(1f))
      Text(SimpleDateFormat("d MMM, h:mm a",Locale.ENGLISH).format(Date(e.time)),
       color=Dim,fontSize=11.sp)}
     Text(e.from+"  →  "+e.to,color=Dim,fontSize=12.sp)}}
   if(entries.size>20)Text("+ "+(entries.size-20)+" older entr(ies) saved.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=4.dp))
   Spacer(Modifier.height(8.dp))
   OutlinedButton(onClick={HistoryLog.clear(ctx);refresh++
     Toast.makeText(ctx,"Update history cleared",Toast.LENGTH_SHORT).show()},
    shape=RoundedCornerShape(18.dp)){
    Text("Clear history",color=Color(0xFFFF453A),fontSize=13.sp)}}}}

// Night Wi-Fi downloads: WorkManager, unmetered network only, ~2-5am window.
fun nextNightDelayMs():Long{
 val now=Calendar.getInstance()
 val target=Calendar.getInstance().apply{
  set(Calendar.HOUR_OF_DAY,2);set(Calendar.MINUTE,0);set(Calendar.SECOND,0)
  set(Calendar.MILLISECOND,0)}
 if(!target.after(now))target.add(Calendar.DAY_OF_YEAR,1)
 return target.timeInMillis-now.timeInMillis}
fun scheduleNightDownloads(ctx:Context){
 val constraints=Constraints.Builder()
  .setRequiredNetworkType(NetworkType.UNMETERED).build()
 val req=PeriodicWorkRequestBuilder<NightDownloadWorker>(24,TimeUnit.HOURS)
  .setInitialDelay(nextNightDelayMs(),TimeUnit.MILLISECONDS)
  .setConstraints(constraints).build()
 WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("r2store-night-wifi",
  ExistingPeriodicWorkPolicy.UPDATE,req)}
fun cancelNightDownloads(ctx:Context){
 WorkManager.getInstance(ctx).cancelUniqueWork("r2store-night-wifi")
 WorkManager.getInstance(ctx).cancelUniqueWork("r2store-night-once")}

class NightDownloadWorker(ctx:Context,params:WorkerParameters):
 CoroutineWorker(ctx,params){
 override suspend fun doWork():Result=withContext(Dispatchers.IO){
  try{
   val prefs=applicationContext.getSharedPreferences("r2store",Context.MODE_PRIVATE)
   if(!prefs.getBoolean("nightWifi",false))return@withContext Result.success()
   val hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
   // Periodic work can drift; only download inside the 2-5am window,
   // otherwise wait for the next night instead of using daytime data.
   if(hour !in 2..4)return@withContext Result.success()
   val (apps,_)=fetchCatalog()
   val wishlist=prefs.getStringSet("wishlist",emptySet())?:emptySet()
   val pending=apps.filter{a->val v=installedVcOf(applicationContext,a.pkg)
    (v>=0&&a.versionCode>v)||(a.id in wishlist&&v<a.versionCode)}
   if(pending.isEmpty())return@withContext Result.success()
   val dir=File(applicationContext.filesDir,"downloads").apply{mkdirs()}
   var downloaded=0
   for(a in pending){
    if(dailyLimitBlockMessage(applicationContext,a.name,a.sizeBytes)!=null)continue
    if(freeSpaceBytes(applicationContext)<a.sizeBytes+50_000_000L)continue
    try{
     val part=File(dir,a.id+".night.part")
     var conn=URL(a.url).openConnection() as HttpURLConnection
     conn.instanceFollowRedirects=true;conn.connectTimeout=15000
     conn.readTimeout=60000;conn.setRequestProperty("User-Agent","R2Store/1.6")
     var code=conn.responseCode;var hops=0
     while(code in 300..399&&hops<6){
      val loc=conn.getHeaderField("Location")?:break;conn.disconnect()
      conn=URL(loc).openConnection() as HttpURLConnection
      conn.instanceFollowRedirects=true;conn.connectTimeout=15000
      conn.readTimeout=60000;conn.setRequestProperty("User-Agent","R2Store/1.6")
      code=conn.responseCode;hops++}
     if(code!=200){conn.disconnect();continue}
     conn.inputStream.use{input->FileOutputStream(part).use{out->
      val buf=ByteArray(64*1024);while(true){val n=input.read(buf)
       if(n<0)break;out.write(buf,0,n)}}}
     if(a.sizeBytes>0&&part.length()!=a.sizeBytes)continue
     if(a.sha!=null){val md=MessageDigest.getInstance("SHA-256")
      part.inputStream().use{val b=ByteArray(64*1024);while(true){
       val n=it.read(b);if(n<0)break;md.update(b,0,n)}}
      val hex=md.digest().joinToString(""){"%02x".format(it)}
      if(hex!=a.sha){part.delete();continue}}
     val apk=File(dir,a.id+".apk")
     if(a.archive=="zip"){var found=false
      ZipInputStream(part.inputStream()).use{z->var e=z.nextEntry
       while(e!=null){if(e.name.endsWith(".apk",true)){
        apk.outputStream().use{z.copyTo(it)};found=true;break};e=z.nextEntry}}
      part.delete();if(!found)continue
     }else{apk.delete();part.renameTo(apk)}
     downloaded++
     recordDailyBytes(applicationContext,a.sizeBytes)
     HistoryLog.add(applicationContext,"Night download",a.name,
      "versionCode "+installedVcOf(applicationContext,a.pkg),a.versionName)
    }catch(e:Exception){}}
   if(downloaded>0){
    val nm=applicationContext.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("updates","App updates",
     NotificationManager.IMPORTANCE_DEFAULT))
    val intent=Intent(applicationContext,MainActivity::class.java)
     .putExtra("tab",3)
     .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pi=PendingIntent.getActivity(applicationContext,9,intent,
     PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    nm.notify(46,NotificationCompat.Builder(applicationContext,"updates")
     .setSmallIcon(android.R.drawable.stat_sys_download_done)
     .setContentTitle("Night downloads ready")
     .setContentText(downloaded.toString()+" app(s) downloaded on Wi-Fi. "+
      "Open R2 Store and tap Install on the app: the safety check runs automatically and Android opens the install screen.")
     .setContentIntent(pi).setAutoCancel(true).build())}
   Result.success()
  }catch(e:Exception){Result.retry()}}}

@Composable fun NightScheduleCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var enabled by remember{mutableStateOf(prefs.getBoolean("nightWifi",false))}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Icon(Icons.Filled.Nightlight,"Night Wi-Fi downloads",tint=Accent,
      modifier=Modifier.size(20.dp))
     Text("  Night Wi-Fi downloads",color=Ink,fontWeight=FontWeight.SemiBold,
      fontSize=16.sp)}
    Text("When on, R2 Store downloads pending updates and wishlist apps "+
     "that are not installed yet, at night (about 2-5am) and only on an "+
     "unmetered network such as Wi-Fi. Mobile data is not used.",
     color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))}
   Switch(checked=enabled,onCheckedChange={on->enabled=on
     prefs.edit().putBoolean("nightWifi",on).apply()
     if(on)scheduleNightDownloads(ctx) else cancelNightDownloads(ctx)
     Toast.makeText(ctx,if(on)"Night Wi-Fi downloads on (about 2-5am, Wi-Fi only)"
      else "Night Wi-Fi downloads off",Toast.LENGTH_SHORT).show()},
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,
     checkedTrackColor=Green))}
  Text("Downloads only: nothing installs by itself at night. In the morning "+
   "you open R2 Store and tap Install: the safety check runs automatically "+
   "and Android opens its install screen for you to confirm, because Android does not allow silent "+
   "installs. Exact start time is decided by Android battery rules inside "+
   "the night window.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
  if(enabled){
   Spacer(Modifier.height(10.dp))
   OutlinedButton(onClick={
     val req=OneTimeWorkRequestBuilder<NightDownloadWorker>()
      .setInitialDelay(nextNightDelayMs(),TimeUnit.MILLISECONDS)
      .setConstraints(Constraints.Builder()
       .setRequiredNetworkType(NetworkType.UNMETERED).build()).build()
     WorkManager.getInstance(ctx).enqueueUniqueWork("r2store-night-once",
      ExistingWorkPolicy.REPLACE,req)
     Toast.makeText(ctx,"Scheduled for tonight (about 2am, Wi-Fi only)",
      Toast.LENGTH_LONG).show()},
    shape=RoundedCornerShape(18.dp)){
    Text("Schedule for tonight",color=Ink,fontSize=13.sp)}}}}

// Installed app sizes: real StorageStats when Android allows it, else the
// real APK file size, labelled honestly either way.
fun appSizeInfo(ctx:Context,a:StoreApp):Pair<Long,String>{
 try{
  val ssm=ctx.getSystemService(StorageStatsManager::class.java)
  val stats=ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT,a.pkg,
   Process.myUserHandle())
  val total=stats.appBytes+stats.dataBytes+stats.cacheBytes
  if(total>0)return total to "app + data + cache (Android storage stats)"
 }catch(e:Exception){}
 val apkSize=try{File(ctx.packageManager.getApplicationInfo(a.pkg,0)
  .sourceDir).length()}catch(e:Exception){0L}
 return apkSize to "APK file size on this phone (data/cache not included)"}

@Composable fun InstalledSizeGraphCard(apps:List<StoreApp>){
 val ctx=LocalContext.current
 val rows=remember(apps){apps.filter{installedVcOf(ctx,it.pkg)>=0}
  .map{a->val (size,label)=appSizeInfo(ctx,a);Triple(a,size,label)}
  .sortedByDescending{it.second}}
 val maxSize=rows.maxOfOrNull{it.second}?:1L
 val total=rows.sumOf{it.second}
 val free=freeSpaceBytes(ctx);val totalSpace=totalSpaceBytes(ctx)
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.BarChart,"Installed app sizes",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Installed app sizes",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text("Free space: "+fmtSize(free)+
   if(totalSpace>0)" of "+fmtSize(totalSpace)+" total on this phone." else ".",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(10.dp))
  if(rows.isEmpty())Text("No catalog apps installed yet, so there is nothing to chart.",
   color=Dim,fontSize=13.sp)
  else{
   Text(rows.size.toString()+" installed app(s)  •  "+fmtSize(total)+" total shown",
    color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
   Spacer(Modifier.height(8.dp))
   rows.forEach{(a,size,label)->
    Column(Modifier.padding(vertical=5.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      AppIcon(a,32);Spacer(Modifier.width(10.dp))
      Text(a.name,color=Ink,fontSize=13.sp,fontWeight=FontWeight.SemiBold,
       modifier=Modifier.weight(1f))
      Text(fmtSize(size),color=Ink,fontSize=13.sp,fontWeight=FontWeight.SemiBold)}
     Spacer(Modifier.height(5.dp))
     Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
      .background(Card2)){
      Box(Modifier.fillMaxWidth(
        if(maxSize>0)(size.toFloat()/maxSize).coerceIn(0.03f,1f) else 0.03f)
       .fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(Accent))}
     Text(label,color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=3.dp))}}
   Text("Sizes are read from this phone. Where Android does not grant "+
    "storage-stats access, only the APK file size is shown and labelled "+
    "as such; app data and cache are then not counted.",
    color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}}}

@Composable fun FavouriteDevCard(apps:List<StoreApp>){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var fav by remember{mutableStateOf(prefs.getBoolean("favDev_Gyan",false))}
 var notify by remember{mutableStateOf(prefs.getBoolean("favDevNotify",true))}
 val devApps=apps.filter{it.dev=="Gyan"}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(if(fav)Icons.Filled.Star else Icons.Filled.StarBorder,
    "Favourite developer",
    tint=if(fav)Color(0xFFFFD60A) else Dim,modifier=Modifier.size(22.dp))
   Text("  Favourite developer",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text("Star Gyan as your favourite developer. Favourite apps get a gold "+
   "star badge and a \"From your favourite developer\" section on Home. "+
   devApps.size.toString()+" app(s) by Gyan in the catalog. Saved on this device.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(10.dp))
  Row(verticalAlignment=Alignment.CenterVertically){
   Text("Gyan is my favourite developer",color=Ink,fontSize=14.sp,
    modifier=Modifier.weight(1f))
   Switch(checked=fav,onCheckedChange={on->fav=on;favDevState.value=on
     prefs.edit().putBoolean("favDev_Gyan",on).apply()},
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,
     checkedTrackColor=Green))}
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text("New-app alerts from favourite developer",color=Ink,fontSize=14.sp)
    Text("Uses the existing 12-hour catalog check. When off and Gyan is "+
     "favourited, new-app notifications are held back; update "+
     "notifications still arrive.",color=Dim,fontSize=12.sp)}
   Switch(checked=notify,onCheckedChange={on->notify=on
     prefs.edit().putBoolean("favDevNotify",on).apply()},
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,
     checkedTrackColor=Green))}}}

// Offline install: APK files already in the store downloads folder.
@Composable fun DownloadedFilesCard(apps:List<StoreApp>,
 onInstall:(StoreApp,File)->Unit){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 val files=remember(refresh){val dir=File(ctx.filesDir,"downloads")
  (dir.listFiles()?.toList()?:emptyList())
   .filter{it.name.endsWith(".apk",true)}.sortedByDescending{it.lastModified()}}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Folder,"Downloaded files",tint=Accent,
    modifier=Modifier.size(20.dp))
   Text("  Downloaded files (offline install)",color=Ink,
    fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  Text("APK files already downloaded by R2 Store. Installing from here "+
   "needs no internet: the same safety check (and parental PIN, if on) "+
   "is shown first, then Android asks you to confirm.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Spacer(Modifier.height(8.dp))
  if(files.isEmpty())Text("No downloaded APK files yet. Download an app first, "+
   "then it can be installed from here offline.",color=Dim,fontSize=13.sp)
  else files.forEach{f->
   val match=apps.firstOrNull{it.id+".apk"==f.name}
   var label=f.name;var sub=fmtSize(f.length())
   if(match!=null){label=match.name+" "+match.versionName
    sub=fmtSize(f.length())+"  •  "+match.cat}
   else try{
    val pi=ctx.packageManager.getPackageArchiveInfo(f.absolutePath,0)
    if(pi!=null){label=(pi.packageName?:"Unknown app")+" "+(pi.versionName?:"")
     sub=fmtSize(f.length())+"  •  not in current catalog"}
   }catch(e:Exception){}
   Row(Modifier.fillMaxWidth().padding(vertical=5.dp)
    .clip(RoundedCornerShape(16.dp)).background(Card2).padding(12.dp),
    verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f)){
     Text(label,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
     Text(sub,color=Dim,fontSize=12.sp)}
    Button(onClick={
      val app=match?:run{
       var pkg="unknown";var vn="";var vc=0
       try{val pi=ctx.packageManager.getPackageArchiveInfo(f.absolutePath,0)
        if(pi!=null){pkg=pi.packageName?:"unknown";vn=pi.versionName?:""
         vc=if(Build.VERSION.SDK_INT>=28)pi.longVersionCode.toInt()
          else @Suppress("DEPRECATION")pi.versionCode}}catch(e:Exception){}
       StoreApp(f.name.removeSuffix(".apk"),pkg,"Gyan","Tools",
        "Downloaded file","APK file already on this phone.","",pkg,vn,vc,
        f.length(),"","apk",null,false,"",emptyList(),null,0,emptyList(),
        false,"","")}
      onInstall(app,f)},
     modifier=Modifier.pressScale(),
     colors=ButtonDefaults.buttonColors(containerColor=Ink,
      contentColor=OnInk),shape=RoundedCornerShape(16.dp),
     contentPadding=PaddingValues(horizontal=14.dp,vertical=6.dp)){
     Text("Install",fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
    TextButton(onClick={if(f.delete()){refresh++
      Toast.makeText(ctx,"Deleted "+f.name,Toast.LENGTH_SHORT).show()}}){
     Text("Delete",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}

// Optional store PIN lock (separate from the parental install PIN).
@Composable fun StorePinCard(enabled:Boolean,onEnabled:(Boolean)->Unit){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var current by remember{mutableStateOf("")}
 var newPin by remember{mutableStateOf("")}
 var confirm by remember{mutableStateOf("")}
 var msg by remember{mutableStateOf("")}
 fun verify(pin:String):Boolean{
  val salt=prefs.getString("storePinSalt","")?:""
  val hash=prefs.getString("storePinHash","")?:""
  return salt.isNotBlank()&&hash.isNotBlank()&&pinHash(salt,pin)==hash}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Lock,"Store PIN lock",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Store PIN lock (optional)",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=16.sp)}
  Text(if(enabled)"ON: R2 Store asks for this PIN every time it opens. "+
    "This is separate from the parental install PIN. Stored only on this "+
    "phone as a salted hash, never in plain text."
   else "OFF: set a 4-6 digit PIN and R2 Store will ask for it when the "+
    "app opens. This is separate from the parental install PIN. Stored "+
    "only on this phone as a salted hash, never in plain text.",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  Text("Forgot the PIN? There is no reset inside the app: clear R2 Store "+
   "app data in Android Settings (Apps, R2 Store, Storage, Clear data). "+
   "That also removes wishlist, ratings and settings saved in the app.",
   color=Color(0xFFFF9F0A),fontSize=12.sp,modifier=Modifier.padding(top=6.dp))
  if(enabled)PinField("Current store PIN",current,{current=it})
  PinField(if(enabled)"New store PIN (4-6 digits)" else "Set store PIN (4-6 digits)",
   newPin,{newPin=it})
  PinField("Confirm store PIN",confirm,{confirm=it})
  if(msg.isNotBlank())Text(msg,color=Color(0xFFFF9F0A),fontSize=13.sp,
   modifier=Modifier.padding(vertical=4.dp))
  Row(Modifier.padding(top=8.dp)){
   Button(onClick={
     when{
      enabled&&!verify(current)->msg="Wrong current PIN. PIN not changed."
      newPin.length<4->msg="PIN must be 4 to 6 digits."
      newPin!=confirm->msg="PIN and confirm PIN do not match."
      else->{val salt=UUID.randomUUID().toString()
       prefs.edit().putString("storePinSalt",salt)
        .putString("storePinHash",pinHash(salt,newPin))
        .putBoolean("storePinEnabled",true).apply();onEnabled(true)
       current="";newPin="";confirm=""
       msg="Store PIN saved. It will be asked next time R2 Store opens."
       Toast.makeText(ctx,"Store PIN saved",Toast.LENGTH_SHORT).show()}}},
    modifier=Modifier.pressScale(),
    colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
    shape=RoundedCornerShape(18.dp)){
    Text(if(enabled)"Change store PIN" else "Set store PIN",
     fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   if(enabled){Spacer(Modifier.width(10.dp))
    OutlinedButton(onClick={
      if(verify(current)){
       prefs.edit().remove("storePinSalt").remove("storePinHash")
        .putBoolean("storePinEnabled",false).apply();onEnabled(false)
       current="";newPin="";confirm="";msg="Store PIN removed."
       Toast.makeText(ctx,"Store PIN removed",Toast.LENGTH_SHORT).show()}
      else msg="Wrong current PIN. PIN not removed."},
     shape=RoundedCornerShape(18.dp)){Text("Remove store PIN",color=Ink)}}}}}

@Composable fun StoreLockScreen(onUnlock:()->Unit){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var pin by remember{mutableStateOf("")}
 var error by remember{mutableStateOf("")}
 var attempts by remember{mutableStateOf(0)}
 Column(Modifier.fillMaxSize().background(Bg).padding(28.dp),
  horizontalAlignment=Alignment.CenterHorizontally,
  verticalArrangement=Arrangement.Center){
  Box(Modifier.size(76.dp).clip(RoundedCornerShape(22.dp)).background(Card2)
   .border(1.dp,LineStrong,RoundedCornerShape(22.dp)),
   contentAlignment=Alignment.Center){
   Icon(Icons.Filled.Lock,"Locked",tint=Ink,modifier=Modifier.size(34.dp))}
  Text("R2 Store is locked",color=Ink,fontSize=24.sp,fontWeight=FontWeight.Bold,
   modifier=Modifier.padding(top=18.dp))
  Text("Enter your store PIN to open R2 Store. This PIN only locks this "+
   "app on this phone.",color=Dim,fontSize=13.sp,
   modifier=Modifier.padding(top=8.dp))
  Spacer(Modifier.height(18.dp))
  PinField("Store PIN",pin,{pin=it;error=""})
  if(error.isNotBlank())Text(error,color=Color(0xFFFF453A),fontSize=13.sp)
  Spacer(Modifier.height(14.dp))
  Button(onClick={
    val salt=prefs.getString("storePinSalt","")?:""
    val hash=prefs.getString("storePinHash","")?:""
    if(attempts>=5)error="Too many wrong attempts. Close R2 Store and reopen it to try again."
    else if(salt.isNotBlank()&&pinHash(salt,pin)==hash)onUnlock()
    else{attempts++;error="Wrong PIN. Try again. Attempt "+attempts+" of 5.";pin=""}},
   modifier=Modifier.fillMaxWidth().pressScale(),
   colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=OnInk),
   shape=RoundedCornerShape(20.dp)){
   Text("Unlock R2 Store",fontWeight=FontWeight.SemiBold,fontSize=15.sp)}
  Text("Forgot the PIN? Clear R2 Store app data in Android Settings "+
   "(Apps, R2 Store, Storage, Clear data). There is no reset inside the app.",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=16.dp))}}

// Collection list screen (derived from catalog categories).
@Composable fun CollectionScreen(key:String,apps:List<StoreApp>,onBack:()->Unit,
 onOpen:(StoreApp)->Unit,installed:(StoreApp)->Int,downloads:Map<String,Dl>,
 onAction:(StoreApp)->Unit,wishlist:Set<String>,onWish:(StoreApp)->Unit,
 localCounts:Map<String,Int>){
 val title=when(key){"AI"->"AI Apps";"All"->"All by Gyan";else->key}
 val list=if(key=="All")apps else apps.filter{it.cat==key}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=60.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Column{Text(title,color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold)
     Text(list.size.toString()+" app(s) in this collection, from the catalog.",
      color=Dim,fontSize=12.sp)}}}
  itemsIndexed(list){i,a->EnterAnim(i){
   AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)},
    a.id in wishlist,{onWish(a)},localCounts[a.id]?:0)}}
  if(list.isEmpty())item{Text("No apps in this collection yet.",color=Dim,
   modifier=Modifier.padding(20.dp))}}}

// Share card image generated on-device with Canvas, shared via FileProvider.
fun shareCardImage(ctx:Context,title:String,subtitle:String,version:String,
 sizeText:String,link:String,initial:String,colors:List<Int>){
 try{
  val w=1080;val h=1350
  val bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(bmp)
  val paint=Paint(Paint.ANTI_ALIAS_FLAG)
  paint.color=android.graphics.Color.BLACK;canvas.drawRect(0f,0f,w.toFloat(),h.toFloat(),paint)
  // glass panel
  paint.color=android.graphics.Color.rgb(16,16,20)
  canvas.drawRoundRect(RectF(60f,60f,w-60f,h-60f),64f,64f,paint)
  paint.style=Paint.Style.STROKE;paint.strokeWidth=3f
  paint.color=android.graphics.Color.argb(70,255,255,255)
  canvas.drawRoundRect(RectF(60f,60f,w-60f,h-60f),64f,64f,paint)
  paint.style=Paint.Style.FILL
  // icon tile with the app colours
  paint.shader=android.graphics.LinearGradient(140f,180f,420f,460f,
   colors.getOrElse(0){android.graphics.Color.DKGRAY},
   colors.getOrElse(1){android.graphics.Color.GRAY},
   android.graphics.Shader.TileMode.CLAMP)
  canvas.drawRoundRect(RectF(140f,180f,420f,460f),72f,72f,paint)
  paint.shader=null
  paint.color=android.graphics.Color.WHITE;paint.textAlign=Paint.Align.CENTER
  paint.typeface=Typeface.create(Typeface.DEFAULT,Typeface.BOLD);paint.textSize=150f
  canvas.drawText(initial,280f,375f,paint)
  paint.textAlign=Paint.Align.LEFT
  paint.textSize=44f;paint.color=android.graphics.Color.rgb(10,132,255)
  canvas.drawText("R2 STORE  •  APPS BY GYAN",140f,580f,paint)
  paint.color=android.graphics.Color.WHITE;paint.textSize=104f
  var titleText=title
  while(paint.measureText(titleText)>w-280&&titleText.length>3)
   titleText=titleText.dropLast(1)
  if(titleText!=title)titleText=titleText.trimEnd()+"…"
  canvas.drawText(titleText,140f,700f,paint)
  paint.typeface=Typeface.DEFAULT;paint.textSize=48f
  paint.color=android.graphics.Color.rgb(154,154,163)
  var sub=subtitle
  while(paint.measureText(sub)>w-280&&sub.length>3)sub=sub.dropLast(1)
  if(sub!=subtitle)sub=sub.trimEnd()+"…"
  canvas.drawText(sub,140f,775f,paint)
  val meta=listOf(version,sizeText).filter{it.isNotBlank()}.joinToString("  •  ")
  if(meta.isNotBlank()){paint.textSize=52f
   paint.color=android.graphics.Color.WHITE
   canvas.drawText(meta,140f,875f,paint)}
  paint.textSize=40f;paint.color=android.graphics.Color.rgb(154,154,163)
  canvas.drawText("Get it on R2 Store:",140f,1010f,paint)
  paint.textSize=36f;paint.color=android.graphics.Color.rgb(100,210,255)
  // wrap the link by characters so the whole URL stays readable
  var rest=link;var y=1075f
  while(rest.isNotEmpty()){
   var n=rest.length
   while(n>1&&paint.measureText(rest.substring(0,n))>w-280)n--
   canvas.drawText(rest.substring(0,n),140f,y,paint)
   rest=rest.substring(n);y+=52f}
  val dir=File(ctx.cacheDir,"sharecards").apply{mkdirs()}
  val file=File(dir,"share-"+title.lowercase().replace(Regex("[^a-z0-9]+"),"-")+".png")
  FileOutputStream(file).use{bmp.compress(Bitmap.CompressFormat.PNG,100,it)}
  val uri=FileProvider.getUriForFile(ctx,"com.gyan.r2store.files",file)
  val intent=Intent(Intent.ACTION_SEND).setType("image/png")
   .putExtra(Intent.EXTRA_STREAM,uri)
   .putExtra(Intent.EXTRA_TEXT,"Get "+title+" on R2 Store (apps by Gyan):\n"+link)
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  ctx.startActivity(Intent.createChooser(intent,"Share "+title+" card"))
 }catch(e:Exception){
  Toast.makeText(ctx,"Could not make the share card image: "+(e.message?:"error"),
   Toast.LENGTH_LONG).show()}}
