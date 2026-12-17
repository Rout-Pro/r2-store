package com.gyan.r2store

// R2 Store v1.7.0 additions. English UI only. Server-backed parts are
// honestly labelled NOT CONFIGURED until the owner sets up a backend;
// nothing here invents server data.

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable fun V17Card(icon:androidx.compose.ui.graphics.vector.ImageVector,title:String,
 sub:String,content:@Composable ()->Unit){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).border(1.dp,Color(0x14FFFFFF),RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(icon,title,tint=Accent,modifier=Modifier.size(20.dp))
   Text("  "+title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  if(sub.isNotBlank())Text(sub,color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
  content()}}

@Composable fun V17Field(label:String,value:String,onValue:(String)->Unit,minLines:Int=1){
 OutlinedTextField(value=value,onValueChange=onValue,
  placeholder={Text(label,color=Dim)},modifier=Modifier.fillMaxWidth().padding(top=10.dp),
  minLines=minLines,maxLines=if(minLines>1)5 else 1,
  colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
   focusedBorderColor=Accent,unfocusedBorderColor=Color(0x33FFFFFF)))}

@Composable fun V17Primary(text:String,onClick:()->Unit){
 Button(onClick=onClick,modifier=Modifier.pressScale(),
  colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Color.Black),
  shape=RoundedCornerShape(18.dp)){Text(text,fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}

@Composable fun V17Ghost(text:String,onClick:()->Unit){
 OutlinedButton(onClick=onClick,shape=RoundedCornerShape(18.dp)){
  Text(text,color=Ink,fontSize=13.sp)}}

// ---- App request: saved on device, share to the developer manually ----
@Composable fun AppRequestCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 var name by remember{mutableStateOf("")}
 var details by remember{mutableStateOf("")}
 var requests by remember{mutableStateOf<List<JSONObject>>(
  try{val arr=JSONArray(prefs.getString("appRequests","[]"))
   (0 until arr.length()).map{arr.getJSONObject(it)}}catch(e:Exception){emptyList()})}
 fun save(list:List<JSONObject>){requests=list
  prefs.edit().putString("appRequests",
   JSONArray().also{a->list.forEach{a.put(it)}}.toString()).apply()}
 fun shareOne(o:JSONObject){
  val text="App request for R2 Store (apps by Gyan):\n\nApp: "+
   o.optString("name")+"\nDetails: "+o.optString("details")+
   "\nRequested: "+o.optString("date")
  ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND)
   .setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Share app request"))}
 V17Card(Icons.Filled.Lightbulb,"Request an app",
  "Tell Gyan which app you want in R2 Store. Requests are saved on this device; "+
  "the request server is NOT CONFIGURED yet, so use Share to send your request "+
  "to the developer yourself. Nothing is uploaded automatically."){
  V17Field("App name you want",name,{name=it})
  V17Field("What should it do? (details)",details,{details=it},minLines=2)
  Spacer(Modifier.height(12.dp))
  V17Primary("Save request"){
   if(name.isBlank())Toast.makeText(ctx,"Write the app name first",Toast.LENGTH_SHORT).show()
   else{val o=JSONObject();o.put("name",name.trim());o.put("details",details.trim())
    o.put("date",SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ENGLISH).format(Date()))
    save(listOf(o)+requests);name="";details=""
    Toast.makeText(ctx,"Request saved on this device",Toast.LENGTH_SHORT).show()}}
  if(requests.isNotEmpty()){
   Text("Your requests ("+requests.size+")",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=14.sp,modifier=Modifier.padding(top=16.dp))
   requests.forEach{o->
    Row(Modifier.fillMaxWidth().padding(top=8.dp).clip(RoundedCornerShape(16.dp))
     .background(Card2).padding(12.dp),verticalAlignment=Alignment.CenterVertically){
     Column(Modifier.weight(1f)){
      Text(o.optString("name"),color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
      if(o.optString("details").isNotBlank())
       Text(o.optString("details"),color=Dim,fontSize=12.sp)
      Text(o.optString("date"),color=Dim,fontSize=11.sp)}
     TextButton(onClick={shareOne(o)}){Text("Share",color=Accent,fontSize=13.sp)}
     TextButton(onClick={save(requests-o)}){
      Text("Delete",color=Color(0xFFFF453A),fontSize=13.sp)}}}}}}}

// ---- Beta channel toggle (catalog beta field, honest when empty) ----
@Composable fun BetaChannelCard(apps:List<StoreApp>){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 val betaApps=apps.filter{it.betaUrl.isNotBlank()}
 V17Card(Icons.Filled.Science,"Beta testing channel",
  "Beta builds are early test versions published in the catalog beta field. "+
  "Turn this on, then open an app page to install its beta build if one is published. "+
  "Beta builds may have bugs; the stable version stays the normal Install button."){
  Row(Modifier.fillMaxWidth().padding(top=10.dp),verticalAlignment=Alignment.CenterVertically){
   Text(if(betaChannelState.value)"Beta channel is ON" else "Beta channel is OFF",
    color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,modifier=Modifier.weight(1f))
   Switch(checked=betaChannelState.value,onCheckedChange={on->
    betaChannelState.value=on;prefs.edit().putBoolean("betaChannel",on).apply()},
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,checkedTrackColor=Green))}
  Text(if(betaApps.isEmpty())
   "No beta build is published in the catalog right now (beta field is empty for every app). "+
   "When Gyan publishes one, it will appear on that app's page."
   else "Beta published for: "+betaApps.joinToString(", "){
    it.name+" "+it.betaVersionName}+".",
   color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))}}

// ---- App news from catalog changelog/history ----
@Composable fun AppNewsCard(apps:List<StoreApp>,onOpen:(StoreApp)->Unit){
 val news=apps.flatMap{a->a.history.map{h->Triple(a,h.date,h)}}
  .sortedByDescending{it.second}.take(8)
 V17Card(Icons.Filled.Newspaper,"App news",
  "Latest changes from the catalog changelog of every app. Tap a news item to open the app."){
  if(news.isEmpty())Text("No changelog entries in the catalog yet.",color=Dim,
   fontSize=13.sp,modifier=Modifier.padding(top=10.dp))
  news.forEach{(a,date,h)->
   Row(Modifier.fillMaxWidth().padding(top=10.dp).clip(RoundedCornerShape(16.dp))
    .background(Card2).pressScale().clickable{onOpen(a)}.padding(12.dp),
    verticalAlignment=Alignment.CenterVertically){
    AppIcon(a,40);Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)){
     Text(a.name+" "+h.version,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
     Text(h.notes,color=Dim,fontSize=12.sp)}
    Text(date,color=Dim,fontSize=11.sp)}}}}

// ---- Download speed test: real small fetch, measured ----
@Composable fun SpeedTestCard(){
 val scope=rememberCoroutineScope()
 var running by remember{mutableStateOf(false)}
 var result by remember{mutableStateOf("")}
 V17Card(Icons.Filled.Speed,"Download speed test",
  "Downloads a small catalog image a few times and measures your real connection. "+
  "It uses a little mobile data if you are not on Wi-Fi. The result is an estimate "+
  "for this moment, not a promise for big downloads."){
  Spacer(Modifier.height(12.dp))
  V17Primary(if(running)"Testing..." else "Run speed test"){
   if(!running){running=true;result=""
    scope.launch(Dispatchers.IO){
     try{
      val url="https://raw.githubusercontent.com/Rout-Pro/r2-store/main/images/iris-banner.png"
      var totalBytes=0L;var firstByteMs=-1L
      val start=System.currentTimeMillis()
      repeat(3){
       val c=URL(url+"?t="+System.currentTimeMillis()).openConnection() as HttpURLConnection
       c.connectTimeout=10000;c.readTimeout=20000
       c.setRequestProperty("Cache-Control","no-cache")
       val t0=System.currentTimeMillis()
       c.inputStream.use{input->val buf=ByteArray(32*1024)
        while(true){val n=input.read(buf);if(n<0)break
         if(firstByteMs<0)firstByteMs=System.currentTimeMillis()-t0
         totalBytes+=n}}
       c.disconnect()}
      val secs=(System.currentTimeMillis()-start)/1000.0
      val mbps=if(secs>0)totalBytes*8.0/secs/1_000_000 else 0.0
      val irisSecs=if(mbps>0)138_145_256.0*8/mbps/1_000_000 else 0.0
      withContext(Dispatchers.Main){running=false
       result="Measured %.1f Mbps (downloaded %s in %.1f s, first byte %d ms). ".format(
        mbps,fmtSize(totalBytes),secs,firstByteMs)+
        "At this speed Iris (about 138 MB) would take roughly "+
        fmtEta(irisSecs.toLong()).removeSuffix(" left")+"."}
     }catch(e:Exception){withContext(Dispatchers.Main){running=false
      result="Speed test failed: "+(e.message?:"no connection")+
       ". Check your internet and try again."}}}}}
  if(result.isNotBlank())Text(result,color=Ink,fontSize=13.sp,
   modifier=Modifier.padding(top=12.dp))}}

// ---- Battery saver: reduces animation work ----
@Composable fun BatterySaverCard(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 V17Card(Icons.Filled.BatterySaver,"Battery saver",
  "Reduces animation: cards appear without the slide-in, press effects and the "+
  "image shimmer stop, and screen changes get faster. Downloads and installs work the same."){
  Row(Modifier.fillMaxWidth().padding(top=10.dp),verticalAlignment=Alignment.CenterVertically){
   Text(if(batterySaverState.value)"Battery saver is ON" else "Battery saver is OFF",
    color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,modifier=Modifier.weight(1f))
   Switch(checked=batterySaverState.value,onCheckedChange={on->
    batterySaverState.value=on;prefs.edit().putBoolean("batterySaver",on).apply()},
    colors=SwitchDefaults.colors(checkedThumbColor=Color.Black,checkedTrackColor=Green))}}}

// ---- Icon pack: in-app icon style ----
val ICON_PACKS=listOf("Glass","Mono","Accent","Outline")
@Composable fun IconPackCard(apps:List<StoreApp>){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 V17Card(Icons.Filled.Palette,"Icon pack",
  "Changes how app icons look inside R2 Store. It does not change icons on your home screen."){
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   ICON_PACKS.forEach{pack->
    Chip(pack,iconPackState.value==pack){
     iconPackState.value=pack;prefs.edit().putString("iconPack",pack).apply()}}}
  if(apps.isNotEmpty())Row(Modifier.padding(top=14.dp),
   horizontalArrangement=Arrangement.spacedBy(12.dp)){
   apps.take(4).forEach{AppIcon(it,52)}}}}}

// ---- Store statistics: local dashboard, honest ----
@Composable fun StatisticsCard(apps:List<StoreApp>,wishlistCount:Int){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("r2store",Context.MODE_PRIVATE)}
 val installed=apps.count{installedVcOf(ctx,it.pkg)>=0}
 val updates=apps.count{val v=installedVcOf(ctx,it.pkg);v>=0&&it.versionCode>v}
 val localDownloads=prefs.all.entries
  .filter{it.key.startsWith("dlcount_")}.sumOf{(it.value as? Int)?:0}
 val ratingsGiven=prefs.all.keys.count{it.startsWith("rating_")}
 val requests=try{JSONArray(prefs.getString("appRequests","[]")).length()}catch(e:Exception){0}
 fun row(label:String,value:String){
 }
 V17Card(Icons.Filled.BarChart,"Store statistics",
  "Your local dashboard for this device. There is no server counting all users yet, "+
  "so these numbers are only from this phone."){
  val rows=listOf(
   "Apps in catalog" to apps.size.toString(),
   "Installed on this phone" to installed.toString(),
   "Updates available" to updates.toString(),
   "Downloads completed here" to localDownloads.toString(),
   "Wishlist apps" to wishlistCount.toString(),
   "Ratings you gave" to ratingsGiven.toString(),
   "App requests saved" to requests.toString(),
   "Free storage" to fmtSize(freeSpaceBytes(ctx))+" of "+fmtSize(totalSpaceBytes(ctx)),
   "R2 Store version" to "v"+STORE_VN)
  rows.forEach{(label,value)->
   Row(Modifier.fillMaxWidth().padding(top=8.dp)){
    Text(label,color=Dim,fontSize=13.sp,modifier=Modifier.weight(1f))
    Text(value,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}}

// ---- Multi-device compare via backup import ----
@Composable fun MultiDeviceCard(apps:List<StoreApp>,onQueueApps:(List<StoreApp>)->Unit){
 val ctx=LocalContext.current
 var text by remember{mutableStateOf("")}
 var result by remember{mutableStateOf("")}
 var missing by remember{mutableStateOf<List<StoreApp>>(emptyList())}
 V17Card(Icons.Filled.Devices,"My other devices",
  "Paste an R2 Store backup from your other phone (Profile, Backup installed apps, "+
  "Share backup) to compare what is installed there and here. There is no account "+
  "sync server yet (NOT CONFIGURED), so the backup file is how devices compare."){
  V17Field("Paste backup JSON from the other phone",text,{text=it},minLines=2)
  Spacer(Modifier.height(12.dp))
  V17Primary("Compare devices"){
   try{val root=JSONObject(text.trim())
    val inst=root.optJSONArray("installed")
     ?:throw Exception("No installed list in that backup.")
    val thereIds=mutableSetOf<String>()
    for(i in 0 until inst.length()){
     val id=inst.optJSONObject(i)?.optString("id")?:""
     if(id.isNotBlank())thereIds+=id}
    val hereIds=apps.filter{installedVcOf(ctx,it.pkg)>=0}.map{it.id}.toSet()
    val nameOf={id:String->apps.firstOrNull{it.id==id}?.name?:id}
    val onlyThere=(thereIds-hereIds).sorted()
    val onlyHere=(hereIds-thereIds).sorted()
    val both=(thereIds intersect hereIds).sorted()
    missing=apps.filter{it.id in onlyThere}
    val profile=root.optString("profileName")
    result="Other device"+(if(profile.isNotBlank())" ($profile)" else "")+
     ": "+thereIds.size+" app(s). This phone: "+hereIds.size+" app(s).\n"+
     "On both: "+(if(both.isEmpty())"none" else both.joinToString(", "){nameOf(it)})+".\n"+
     "Only on the other device: "+
     (if(onlyThere.isEmpty())"none" else onlyThere.joinToString(", "){nameOf(it)})+".\n"+
     "Only on this phone: "+
     (if(onlyHere.isEmpty())"none" else onlyHere.joinToString(", "){nameOf(it)})+"."
   }catch(e:Exception){missing=emptyList()
    result="Could not read that backup: "+(e.message?:"invalid JSON")+
     ". Paste the full backup JSON from the other phone."}}
  if(result.isNotBlank())Text(result,color=Ink,fontSize=13.sp,
   modifier=Modifier.padding(top=12.dp))
  if(missing.isNotEmpty()){Spacer(Modifier.height(10.dp))
   V17Primary("Install the "+missing.size+" missing app(s)"){onQueueApps(missing)}}}}

// ---- Help FAQ chat: local answers, no server ----
data class Faq(val q:String,val a:String,val keys:List<String>)
val FAQS=listOf(
 Faq("How do I install an app?",
  "Open the app page and tap Install. R2 Store downloads the APK, shows a safety "+
  "check (size, SHA-256, signature, permissions), then Android installs it. The "+
  "first time, Android asks you to allow installs from R2 Store once.",
  listOf("install","download","apk","allow","unknown")),
 Faq("Why does Android ask to allow installs?",
  "R2 Store is not the Play Store, so Android asks once for permission to install "+
  "apps from it. Allow it in Settings, then tap Install again.",
  listOf("allow","permission","unknown","blocked","settings")),
 Faq("How do updates work?",
  "The store checks the catalog every 12 hours and on launch. Updates appear in the "+
  "Updates tab and can notify you. Auto-update can queue downloads, but you always "+
  "confirm each install in the safety check.",
  listOf("update","new version","upgrade")),
 Faq("Is my rating sent to a server?",
  "Only if the owner has set up the Supabase backend in Profile. Until then ratings, "+
  "reviews and download counts stay on this device and are labelled that way.",
  listOf("rating","review","server","star","backend","supabase")),
 Faq("How do I request a new app?",
  "Profile, Request an app. Save your request, then Share it to Gyan. The request "+
  "server is not configured yet, so sharing is how it reaches the developer.",
  listOf("request","new app","want","add app")),
 Faq("What is the beta channel?",
  "Early test builds published in the catalog beta field. Turn it on in Profile, "+
  "then an app page shows its beta build if one is published. Beta may have bugs.",
  listOf("beta","test","testing","early")),
 Faq("Download stopped or failed. What now?",
  "Tap Retry. Partial downloads are kept and resume with an HTTP Range request "+
  "where the server allows it. Check free storage and Wi-Fi-only setting in Profile.",
  listOf("failed","stopped","resume","retry","slow","stuck")),
 Faq("How do I move my apps to a new phone?",
  "Profile, Backup installed apps, Share backup. On the new phone paste it in "+
  "Backup restore or My other devices and queue the missing apps.",
  listOf("backup","new phone","move","transfer","device")),
 Faq("How do I share an app with a friend?",
  "Open the app page and tap Share, Gift this app, QR code or Share card image. "+
  "Your friend installs R2 Store from the link, then installs the app inside.",
  listOf("share","gift","friend","qr","send")),
 Faq("What is the parental PIN?",
  "An optional PIN asked before every install, set in Profile. It is stored only "+
  "as a salted hash on this device. There is also an optional store lock PIN.",
  listOf("pin","parental","lock","child","kids")))

@Composable fun HelpCard(){
 var query by remember{mutableStateOf("")}
 var answer by remember{mutableStateOf(
  "Ask me about installing, updates, ratings, beta, backup, sharing or PIN. "+
  "Answers are local help text inside the app; there is no support server yet "+
  "(NOT CONFIGURED), so I cannot read messages sent anywhere else.")}
 fun ask(q:String){
  val words=q.lowercase().split(Regex("[^a-z0-9]+")).filter{it.length>2}
  val best=FAQS.maxByOrNull{f->f.keys.count{k->words.any{w->w.contains(k)||k.contains(w)}}}
  val score=best?.keys?.count{k->words.any{w->w.contains(k)||k.contains(w)}}?:0
  answer=if(best!=null&&score>0)best.q+"\n"+best.a
   else "I do not have a local answer for that yet. Try words like install, update, "+
    "rating, beta, backup, share or PIN. For anything else, share your question "+
    "with Gyan directly."}
 V17Card(Icons.Filled.SupportAgent,"Help",
  "Quick answers inside the app. Tap a topic or type your question."){
  Spacer(Modifier.height(10.dp))
  val topics=listOf("Install an app","Updates","Rating server","Beta channel",
   "Backup to new phone","Parental PIN")
  Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
   topics.chunked(2).forEach{pair->
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     pair.forEach{t->Chip(t,false){query=t;ask(t)}}}}}
  V17Field("Type your question",query,{query=it})
  Spacer(Modifier.height(12.dp))
  V17Primary("Ask"){ask(query)}
  Text(answer,color=Ink,fontSize=13.sp,modifier=Modifier.padding(top=12.dp))}}

// ---- Beta build on the app page ----
@Composable fun BetaDetailCard(a:StoreApp,installed:Int,dl:Dl,onBeta:()->Unit){
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp).clip(RoundedCornerShape(24.dp))
  .background(Card).border(1.dp,Color(0x14FFFFFF),RoundedCornerShape(24.dp)).padding(20.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.Science,"Beta",tint=Accent,modifier=Modifier.size(20.dp))
   Text("  Beta testing",color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)}
  when{
   a.betaUrl.isBlank()->Text(
    "No beta build is published for "+a.name+" in the catalog beta field yet. "+
    "The stable "+a.versionName+" above is the current release.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
   !betaChannelState.value->Text(
    "A beta build ("+a.betaVersionName+") is published for "+a.name+
    ", but the beta channel is OFF. Turn it on in Profile, Beta testing channel, "+
    "then come back here to install it.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
   else->{
    Text("Beta "+a.betaVersionName+
     (if(a.betaSizeBytes>0)"  •  "+fmtSize(a.betaSizeBytes) else "")+
     (if(a.betaNotes.isNotBlank())"\n"+a.betaNotes else "")+
     "\nBeta builds may have bugs. The same safety check and parental PIN apply "+
     "before install. Installed versionCode here: "+
     (if(installed<0)"not installed" else installed.toString())+
     ", beta versionCode: "+a.betaVersionCode+".",
     color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
    Spacer(Modifier.height(12.dp))
    V17Primary(if(dl is Dl.Running)"Downloading ${dl.pct}%"
     else "Install beta "+a.betaVersionName){onBeta()}}}}}
