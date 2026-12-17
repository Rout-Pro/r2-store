package com.gyan.r2store

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class StoreApp(val id:String,val name:String,val dev:String,val cat:String,val sub:String,
 val about:String,val whatsNew:String,val pkg:String,val versionName:String,val versionCode:Int,
 val sizeBytes:Long,val url:String,val archive:String,val sha:String?,val featured:Boolean)

sealed interface Dl { object Idle:Dl; data class Running(val pct:Int,val paused:Boolean=false):Dl
 data class Done(val file:File):Dl; data class Failed(val msg:String):Dl }

val Bg=Color(0xFF000000); val Card=Color(0xFF101014); val Card2=Color(0xFF17171D)
val Ink=Color(0xFFF5F5F7); val Dim=Color(0xFF9A9AA3); val Accent=Color(0xFF0A84FF)
val Green=Color(0xFF30D158); val Glass=Color(0xE61A1A20)

fun parseCatalog(json:String):List<StoreApp>{
 val arr=JSONObject(json).getJSONArray("apps"); val out=mutableListOf<StoreApp>()
 for(i in 0 until arr.length()){val o=arr.getJSONObject(i)
  out+=StoreApp(o.getString("id"),o.getString("name"),o.optString("dev","Gyan"),o.getString("cat"),
   o.getString("sub"),o.getString("about"),o.optString("whatsNew"),o.getString("package"),
   o.getString("versionName"),o.getInt("versionCode"),o.getLong("sizeBytes"),o.getString("downloadUrl"),
   o.optString("archive","apk"),o.optString("sha256").ifBlank{null},o.optBoolean("featured"))}
 return out}

fun iconFor(a:StoreApp):ImageVector=when(a.id){
 "iris"->Icons.Filled.AutoAwesome; "r2ble"->Icons.Filled.Bluetooth; "r2pro"->Icons.Filled.PlayCircle
 "agentx"->Icons.Filled.SmartToy; "rout"->Icons.Filled.Brush; "max"->Icons.Filled.Chat
 else->Icons.Filled.Apps}
fun colorsFor(a:StoreApp):List<Color> = when(a.id){
 "iris"->listOf(Color(0xFF123B4F),Color(0xFF0E7C86)); "r2ble"->listOf(Color(0xFF0A2A5E),Color(0xFF0A84FF))
 "r2pro"->listOf(Color(0xFF3B0A4F),Color(0xFFBF5AF2)); "agentx"->listOf(Color(0xFF0B3D2E),Color(0xFF30D158))
 "rout"->listOf(Color(0xFF4F2A0A),Color(0xFFFF9F0A)); else->listOf(Color(0xFF2C2C34),Color(0xFF636366))}
fun fmtSize(b:Long):String=if(b>=1000000)"%.0f MB".format(b/1000000.0) else "%.0f KB".format(b/1000.0)

class MainActivity:ComponentActivity(){
 override fun onCreate(s:Bundle?){super.onCreate(s)
  setContent{MaterialTheme(colorScheme=darkColorScheme(background=Bg,surface=Card,onBackground=Ink,onSurface=Ink)){StoreRoot()}}}}

@Composable fun StoreRoot(){
 val ctx=LocalContext.current; val scope=rememberCoroutineScope()
 var apps by remember{mutableStateOf<List<StoreApp>>(emptyList())}
 var tab by remember{mutableStateOf(0)}; var detail by remember{mutableStateOf<StoreApp?>(null)}
 var query by remember{mutableStateOf("")}; var cat by remember{mutableStateOf("All")}
 var refresh by remember{mutableStateOf(0)}
 val downloads=remember{mutableStateMapOf<String,Dl>()}
 val jobs=remember{mutableMapOf<String,Job>()}
 val paused=remember{mutableStateMapOf<String,Boolean>()}

 fun installedVc(pkg:String):Int{refresh;return try{
   val pi=ctx.packageManager.getPackageInfo(pkg,0)
   if(Build.VERSION.SDK_INT>=28)pi.longVersionCode.toInt() else @Suppress("DEPRECATION")pi.versionCode
  }catch(e:Exception){-1}}

 LaunchedEffect(Unit){
  apps=parseCatalog(ctx.assets.open("catalog.json").bufferedReader().readText())
  withContext(Dispatchers.IO){try{
   val c=URL("https://raw.githubusercontent.com/Rout-Pro/r2-store/main/catalog.json").openConnection() as HttpURLConnection
   c.connectTimeout=8000;c.readTimeout=8000
   if(c.responseCode==200){val parsed=parseCatalog(c.inputStream.bufferedReader().readText())
    if(parsed.isNotEmpty())withContext(Dispatchers.Main){apps=parsed}}
  }catch(e:Exception){}}}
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
    conn.setRequestProperty("User-Agent","R2Store/1.0")
    var code=conn.responseCode; var hops=0
    while(code in 300..399&&hops<6){val loc=conn.getHeaderField("Location")?:break;conn.disconnect()
     conn=URL(loc).openConnection() as HttpURLConnection;conn.instanceFollowRedirects=true
     conn.setRequestProperty("User-Agent","R2Store/1.0");code=conn.responseCode;hops++}
    if(code!=200)throw Exception("Server returned $code")
    val total=if(conn.contentLengthLong>0)conn.contentLengthLong else a.sizeBytes
    var done=0L; val buf=ByteArray(64*1024)
    conn.inputStream.use{input->part.outputStream().use{out->
     while(true){
      while(paused[a.id]==true){withContext(Dispatchers.Main){downloads[a.id]=Dl.Running((done*100/total).toInt(),true)};delay(300)}
      if(!isActive){part.delete();withContext(Dispatchers.Main){downloads[a.id]=Dl.Idle};return@launch}
      val n=input.read(buf);if(n<0)break;out.write(buf,0,n);done+=n
      val pct=(done*100/total).toInt().coerceIn(0,100)
      withContext(Dispatchers.Main){downloads[a.id]=Dl.Running(pct)}}}}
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

 val updates=apps.filter{val v=installedVc(it.pkg);v>=0&&it.versionCode>v}
 Box(Modifier.fillMaxSize().background(Bg)){
  if(detail!=null){val d=detail!!
   DetailScreen(d,installedVc(d.pkg),downloads[d.id]?:Dl.Idle,{detail=null},{act(d)})
  }else{
   when(tab){
    0->HomeScreen(apps,cat,{cat=it},{detail=it},{installedVc(it.pkg)},downloads,{act(it)},{tab=1})
    1->SearchScreen(apps,query,{query=it},{detail=it})
    2->AppsScreen(apps,cat,{cat=it},{detail=it})
    3->UpdatesScreen(updates,{detail=it},{startDownload(it)},downloads)
    else->ProfileScreen(apps.size,updates.size)
   }
   Dock(tab,updates.size){tab=it}
  }}}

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
    Row(Modifier.clip(RoundedCornerShape(26.dp)).background(if(sel)Ink else Color.Transparent)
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

@Composable fun CategorySwitch(cat:String,onCat:(String)->Unit){
 val cats=listOf("All","AI","Tools","Entertainment","Create")
 Row(Modifier.padding(horizontal=20.dp,vertical=8.dp).clip(RoundedCornerShape(24.dp)).background(Glass)
  .border(1.dp,Color(0x2AFFFFFF),RoundedCornerShape(24.dp)).padding(4.dp)
  .horizontalScroll(rememberScrollState())){
  cats.forEach{c->val sel=cat==c
   val bg by animateColorAsState(if(sel)Ink else Color.Transparent,tween(350),label="cat")
   Box(Modifier.clip(RoundedCornerShape(20.dp)).background(bg).clickable{onCat(c)}
    .padding(horizontal=16.dp,vertical=8.dp)){
    Text(c,color=if(sel)Color.Black else Dim,fontSize=14.sp,
     fontWeight=if(sel)FontWeight.SemiBold else FontWeight.Normal)}}}}

@Composable fun AppIcon(a:StoreApp,size:Int=56){
 Box(Modifier.size(size.dp).clip(RoundedCornerShape((size/4).dp))
  .background(Brush.linearGradient(colorsFor(a))),contentAlignment=Alignment.Center){
  Icon(iconFor(a),a.name,tint=Color.White,modifier=Modifier.size((size/2).dp))}}

@Composable fun ActionButton(a:StoreApp,installed:Int,dl:Dl,onAction:()->Unit){
 val label=when(dl){is Dl.Running->if(dl.paused)"Resume ${dl.pct}%" else "${dl.pct}%  ❚❚"
  is Dl.Done->"Install";is Dl.Failed->"Retry"
  else->when{installed<0->"Install";installed<a.versionCode->"Update";else->"Open"}}
 Column(horizontalAlignment=Alignment.CenterHorizontally){
  Button(onClick=onAction,colors=ButtonDefaults.buttonColors(
   containerColor=if(label=="Open")Card2 else Ink,contentColor=if(label=="Open")Ink else Color.Black),
   shape=RoundedCornerShape(20.dp),contentPadding=PaddingValues(horizontal=18.dp,vertical=8.dp)){
   Text(label,fontWeight=FontWeight.SemiBold,fontSize=14.sp)}
  if(dl is Dl.Running)LinearProgressIndicator(progress={dl.pct/100f},color=Accent,
   trackColor=Card2,modifier=Modifier.width(84.dp).padding(top=6.dp).clip(RoundedCornerShape(3.dp)))
  if(dl is Dl.Failed)Text(dl.msg,color=Color(0xFFFF453A),fontSize=11.sp,
   modifier=Modifier.width(110.dp).padding(top=4.dp))}}

@Composable fun AppCard(a:StoreApp,installed:Int,dl:Dl,onOpen:()->Unit,onAction:()->Unit){
 Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=5.dp).clip(RoundedCornerShape(22.dp))
  .background(Card).border(1.dp,Color(0x14FFFFFF),RoundedCornerShape(22.dp))
  .clickable{onOpen()}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
  AppIcon(a);Spacer(Modifier.width(14.dp))
  Column(Modifier.weight(1f)){Text(a.name,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
   Text(a.sub,color=Dim,fontSize=13.sp)
   Text("${a.versionName}  •  ${fmtSize(a.sizeBytes)}  •  ${a.cat}",color=Dim,fontSize=12.sp)}
  ActionButton(a,installed,dl,onAction)}}

@Composable fun HomeScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit,
 installed:(StoreApp)->Int,downloads:Map<String,Dl>,onAction:(StoreApp)->Unit,onSearch:()->Unit){
 val featured=apps.firstOrNull{it.featured}?:apps.firstOrNull()
 val list=apps.filter{cat=="All"||it.cat==cat}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();SearchPill("",{},enabled=false,onClick=onSearch)}
  if(featured!=null)item{
   Text("Featured",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,10.dp,20.dp,8.dp))
   Column(Modifier.padding(horizontal=20.dp).clip(RoundedCornerShape(26.dp))
    .background(Brush.linearGradient(listOf(Color(0xFF0B1B24),Color(0xFF101014))))
    .border(1.dp,Color(0x22FFFFFF),RoundedCornerShape(26.dp)).padding(20.dp)){
    Text("FEATURED APP",color=Accent,fontSize=12.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(8.dp));AppIcon(featured,64)
    Text(featured.name,color=Ink,fontSize=30.sp,fontWeight=FontWeight.Bold)
    Text(featured.about,color=Dim,fontSize=14.sp)
    Text("${featured.versionName}  •  ${fmtSize(featured.sizeBytes)}  •  ${featured.cat}",
     color=Dim,fontSize=13.sp,modifier=Modifier.padding(vertical=10.dp))
    Row{ActionButton(featured,installed(featured),downloads[featured.id]?:Dl.Idle){onAction(featured)}
     Spacer(Modifier.width(10.dp))
     OutlinedButton(onClick={onOpen(featured)},shape=RoundedCornerShape(20.dp)){Text("Details",color=Ink)}}}}
  item{CategorySwitch(cat,onCat)
   Text(if(cat=="All")"All apps" else cat,color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(20.dp,8.dp,20.dp,4.dp))}
  items(list){a->AppCard(a,installed(a),downloads[a.id]?:Dl.Idle,{onOpen(a)},{onAction(a)})}
  if(list.isEmpty())item{Text("No apps in this category yet.",color=Dim,modifier=Modifier.padding(20.dp))}}}

@Composable fun SearchScreen(apps:List<StoreApp>,query:String,onQuery:(String)->Unit,onOpen:(StoreApp)->Unit){
 val list=apps.filter{query.isBlank()||(it.name+" "+it.sub+" "+it.cat).contains(query,true)}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();SearchPill(query,onQuery)}
  items(list){a->AppCard(a,-1,Dl.Idle,{onOpen(a)},{onOpen(a)})}
  if(list.isEmpty())item{Text("No app found for \"$query\".",color=Dim,modifier=Modifier.padding(20.dp))}}}

@Composable fun AppsScreen(apps:List<StoreApp>,cat:String,onCat:(String)->Unit,onOpen:(StoreApp)->Unit){
 val list=apps.filter{cat=="All"||it.cat==cat}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();CategorySwitch(cat,onCat)}
  items(list){a->AppCard(a,-1,Dl.Idle,{onOpen(a)},{onOpen(a)})}}}

@Composable fun UpdatesScreen(updates:List<StoreApp>,onOpen:(StoreApp)->Unit,
 onUpdate:(StoreApp)->Unit,downloads:Map<String,Dl>){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=110.dp)){
  item{Header();Text("Updates",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold,
   modifier=Modifier.padding(20.dp,10.dp,20.dp,4.dp))}
  if(updates.isEmpty())item{Column(Modifier.padding(20.dp)){
   Icon(Icons.Filled.CheckCircle,"ok",tint=Green,modifier=Modifier.size(40.dp))
   Text("All apps are up to date.",color=Dim,modifier=Modifier.padding(top=10.dp))}}
  items(updates){a->AppCard(a,0,downloads[a.id]?:Dl.Idle,{onOpen(a)},{onUpdate(a)})}}}

@Composable fun ProfileScreen(total:Int,updates:Int){
 Column(Modifier.fillMaxSize().padding(bottom=110.dp)){Header()
  Column(Modifier.padding(20.dp).clip(RoundedCornerShape(24.dp)).background(Card).padding(20.dp)){
   Box(Modifier.size(64.dp).clip(CircleShape)
    .background(Brush.linearGradient(listOf(Accent,Color(0xFFBF5AF2)))),
    contentAlignment=Alignment.Center){
    Text("G",color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Bold)}
   Text("Gyan",color=Ink,fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
   Text("Developer  •  $total apps published  •  $updates update(s) available",color=Dim,fontSize=14.sp)
   Spacer(Modifier.height(14.dp))
   Text("R2 Store downloads apps directly from Gyan's GitHub. Android will ask once to allow installs from R2 Store.",
    color=Dim,fontSize=13.sp)}}}

@Composable fun DetailScreen(a:StoreApp,installed:Int,dl:Dl,onBack:()->Unit,onAction:()->Unit){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=40.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Text(a.name,color=Ink,fontSize=18.sp,fontWeight=FontWeight.SemiBold)}
   Column(Modifier.padding(horizontal=20.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){AppIcon(a,76);Spacer(Modifier.width(16.dp))
     Column{Text(a.name,color=Ink,fontSize=26.sp,fontWeight=FontWeight.Bold)
      Text(a.sub,color=Dim);Text("by ${a.dev}",color=Accent,fontSize=13.sp)}}
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp),
     horizontalArrangement=Arrangement.SpaceBetween){
     Stat("Version",a.versionName);Stat("Size",fmtSize(a.sizeBytes));Stat("Category",a.cat)
     Stat("Status",when{installed<0->"Not installed";installed<a.versionCode->"Update";else->"Installed"})}
    Spacer(Modifier.height(18.dp));ActionButton(a,installed,dl,onAction)
    Text("About",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=22.dp,bottom=6.dp))
    Text(a.about,color=Dim,fontSize=15.sp)
    Text("What's new",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold,
     modifier=Modifier.padding(top=20.dp,bottom=6.dp))
    Text(a.whatsNew,color=Dim,fontSize=15.sp)
    Text("Package: ${a.pkg}",color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=20.dp))}}}}

@Composable fun Stat(label:String,value:String){Column(horizontalAlignment=Alignment.CenterHorizontally){
 Text(value,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
 Text(label,color=Dim,fontSize=11.sp)}}
