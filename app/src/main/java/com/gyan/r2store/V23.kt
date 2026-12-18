package com.gyan.r2store

// R2 Store v2.3.0 — listing fix round from Gyan's video feedback.
// Play-Store-style compact listing: full-width Install, Uninstall+Open
// after install, heart-only wishlist, safety/permissions on their own
// page, small two-row related apps, grouped professional Profile.

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

fun openUninstall(ctx:Context,a:StoreApp){
 try{ctx.startActivity(Intent(Intent.ACTION_DELETE,
   Uri.parse("package:"+a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
 catch(e:Exception){Toast.makeText(ctx,
   "Android could not open the uninstall screen for "+a.name,
   Toast.LENGTH_LONG).show()}}

// Compact pill action (Support / Share / Share card / Gift row).
@Composable fun SmallAction(icon:ImageVector,label:String,tint:Color=Ink,
 onClick:()->Unit){
 Row(Modifier.clip(RoundedCornerShape(50)).background(Card)
  .border(1.dp,LineStrong,RoundedCornerShape(50))
  .clickable{onClick()}.padding(horizontal=13.dp,vertical=8.dp),
  verticalAlignment=Alignment.CenterVertically){
  Icon(icon,label,tint=tint,modifier=Modifier.size(16.dp))
  Text("  "+label,color=Ink,fontSize=13.sp,fontWeight=FontWeight.Medium)}}

// Heart-only wishlist with a small pop animation. No text.
@Composable fun HeartButton(wished:Boolean,onWish:()->Unit){
 val scale by animateFloatAsState(if(wished)1.18f else 1f,
  spring(dampingRatio=Spring.DampingRatioMediumBouncy,
   stiffness=Spring.StiffnessMedium),label="heart")
 IconButton(onClick=onWish,modifier=Modifier.size(40.dp)){
  Icon(if(wished)Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
   if(wished)"Saved to Wishlist" else "Save to Wishlist",
   tint=if(wished)R2Red else Dim,
   modifier=Modifier.size(25.dp).scale(scale))}}

// Play-Store-style primary area.
// Not installed: full-width Install pill.
// Update available: full-width Update pill + Uninstall beside it.
// Installed & current: Uninstall (outlined) + Open (filled), same place.
@Composable fun PrimaryInstallArea(a:StoreApp,installed:Int,dl:Dl,
 onAction:()->Unit){
 val ctx=LocalContext.current
 val busy=dl is Dl.Running||dl is Dl.Queued
 val label=when(dl){is Dl.Queued->"Waiting — tap to cancel"
  is Dl.Running->if(dl.paused)"Resume download  •  ${dl.pct}%"
   else "Downloading ${dl.pct}%  •  tap to pause"
  is Dl.Done->"Install"
  is Dl.Failed->"Retry download"
  else->when{installed<0->"Install"
   installed<a.versionCode->"Update";else->"Open"}}
 Column{
  if(installed>=a.versionCode&&!busy&&dl !is Dl.Done&&dl !is Dl.Failed){
   Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
    OutlinedButton(onClick={openUninstall(ctx,a)},
     modifier=Modifier.weight(1f).height(48.dp),
     shape=RoundedCornerShape(50),
     border=BorderStroke(1.dp,LineStrong)){
     Text("Uninstall",color=Ink,fontWeight=FontWeight.SemiBold,
      fontSize=15.sp)}
    Button(onClick=onAction,modifier=Modifier.weight(1f).height(48.dp),
     colors=ButtonDefaults.buttonColors(
      containerColor=R2Red,contentColor=Color.White),
     shape=RoundedCornerShape(50)){
     Text("Open",fontWeight=FontWeight.Bold,fontSize=15.sp)}}}
  else{
   Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
    Button(onClick=onAction,
     modifier=Modifier.weight(1f).height(48.dp),
     colors=ButtonDefaults.buttonColors(
      containerColor=R2Red,contentColor=Color.White),
     shape=RoundedCornerShape(50)){
     Text(label,fontWeight=FontWeight.Bold,fontSize=15.sp)}
    if(installed>=0&&!busy)OutlinedButton(
     onClick={openUninstall(ctx,a)},
     modifier=Modifier.height(48.dp),shape=RoundedCornerShape(50),
     border=BorderStroke(1.dp,LineStrong)){
     Text("Uninstall",color=Ink,fontWeight=FontWeight.SemiBold,
      fontSize=14.sp)}}}
  if(dl is Dl.Running){
   LinearProgressIndicator(progress={dl.pct/100f},
    color=R2Red,trackColor=Card2,
    modifier=Modifier.fillMaxWidth().padding(top=10.dp).height(5.dp)
     .clip(RoundedCornerShape(3.dp)))
   Text(if(dl.paused)"Paused — partial file kept for resume"
    else "${fmtSpeed(dl.speedBps)}  •  ${fmtEta(dl.etaSec)}"+
     if(dl.resumedFrom>0)"  •  resumed from ${fmtSize(dl.resumedFrom)}"
     else "",
    color=Dim,fontSize=11.sp,modifier=Modifier.padding(top=5.dp))}
  if(dl is Dl.Failed)Text(dl.msg,color=Color(0xFFFF453A),fontSize=12.sp,
   modifier=Modifier.padding(top=6.dp))}}

// Verified-developer explanation behind a small info icon (the long
// sentence no longer sits on the listing).
@Composable fun VerifiedInfoDialog(a:StoreApp,onClose:()->Unit){
 Dialog(onDismissRequest=onClose){
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
   .background(Card).border(1.dp,Line,RoundedCornerShape(26.dp))
   .padding(22.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Filled.Verified,"Verified developer",tint=Accent,
     modifier=Modifier.size(24.dp))
    Text("  Verified developer",color=Ink,fontSize=17.sp,
     fontWeight=FontWeight.Bold)}
   Text(a.name+" is published by the store owner (Gyan) in this "+
    "catalog. The download comes from Gyan's GitHub release, and "+
    "R2 Store checks the file size and SHA-256 before install.",
    color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=10.dp))
   Spacer(Modifier.height(14.dp))
   Button(onClick=onClose,
    colors=ButtonDefaults.buttonColors(containerColor=Ink,
     contentColor=OnInk),shape=RoundedCornerShape(18.dp)){
    Text("Got it",fontWeight=FontWeight.SemiBold)}}}}

// Safety & permissions get their own page, Play-Store style. The
// listing only shows one tappable row that opens this.
@Composable fun SafetyInfoPage(a:StoreApp,installed:Int,dl:Dl,
 onBack:()->Unit,onBeta:()->Unit){
 LazyColumn(Modifier.fillMaxSize().background(Bg),
  contentPadding=PaddingValues(bottom=40.dp)){
  item{
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick=onBack){
     Icon(Icons.Filled.ArrowBack,"Back",tint=Ink)}
    Column{
     Text("Safety & permissions",color=Ink,fontSize=18.sp,
      fontWeight=FontWeight.SemiBold)
     Text(a.name+"  •  "+a.versionName,color=Dim,fontSize=12.sp)}}
   Column(Modifier.padding(horizontal=20.dp)){
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
     .background(Card).border(1.dp,Line,RoundedCornerShape(20.dp))
     .padding(16.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Icon(Icons.Filled.VerifiedUser,"Safety check",tint=Green,
       modifier=Modifier.size(20.dp))
      Text("  Safety check before install",color=Ink,
       fontWeight=FontWeight.SemiBold,fontSize=15.sp)}
     Text("Expected size: ${fmtSize(a.sizeBytes)} (${a.sizeBytes} bytes)",
      color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))
     Text("Catalog SHA-256: "+(a.sha?:"Not listed in catalog"),
      color=Dim,fontSize=12.sp)
     Text("Source: "+(try{java.net.URL(a.url).host}
      catch(e:Exception){"Unknown"}),color=Dim,fontSize=13.sp)
     Text("After download, R2 Store checks the file size and "+
      "SHA-256, reads the app signature and permissions, and shows "+
      "the result before you install. Updates download the full APK "+
      "(no partial/delta updates). Interrupted downloads keep their "+
      "partial file and resume where the server allows it.",
      color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))}
    Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
     .background(Card).border(1.dp,Line,RoundedCornerShape(20.dp))
     .padding(16.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Icon(Icons.Filled.Lock,"Permissions",tint=Accent,
       modifier=Modifier.size(20.dp))
      Text("  Permissions",color=Ink,fontWeight=FontWeight.SemiBold,
       fontSize=15.sp)}
     if(a.permissions.isNotEmpty()){
      Text("Listed in the catalog for this app:",color=Dim,
       fontSize=13.sp,modifier=Modifier.padding(top=8.dp))
      permissionLines(a.permissions).forEach{line->
       Text("•  "+line,color=Ink,fontSize=13.sp,
        modifier=Modifier.padding(top=3.dp))}
      Text("The exact list is also read from the downloaded APK "+
       "and shown in the safety check before you install.",
       color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}
     else Text("No permission list is published in the catalog for "+
      "this app yet. Before you install, R2 Store reads the real "+
      "permission list from the downloaded APK and shows it in "+
      "plain English in the safety check, so you can cancel if "+
      "anything looks wrong.",
      color=Dim,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))}}}
  item{CompatibilityCard(a,installed)}
  item{DataSafetyCard(a)}
  item{BetaDetailCard(a,installed,dl){onBeta()}}}}

// Small related-app card for the two-row horizontal scroller.
@Composable fun RelatedSmallCard(a:StoreApp,installed:Int,dl:Dl,
 onOpen:()->Unit,onAction:()->Unit){
 Column(Modifier.width(148.dp).clip(RoundedCornerShape(20.dp))
  .background(Card).border(1.dp,Line,RoundedCornerShape(20.dp))
  .clickable{onOpen()}.padding(12.dp)){
  AppIcon(a,48)
  Text(a.name,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,
   maxLines=1,overflow=TextOverflow.Ellipsis,
   modifier=Modifier.padding(top=9.dp))
  Text(a.sub,color=Dim,fontSize=11.sp,maxLines=1,
   overflow=TextOverflow.Ellipsis)
  Text(ratingText(a)+"  •  "+fmtSize(a.sizeBytes),color=Dim,
   fontSize=11.sp,modifier=Modifier.padding(top=3.dp,bottom=9.dp))
  val label=when(dl){is Dl.Queued->"Queued"
   is Dl.Running->"${dl.pct}%";is Dl.Done->"Install"
   is Dl.Failed->"Retry"
   else->when{installed<0->"Install"
    installed<a.versionCode->"Update";else->"Open"}}
  Button(onClick=onAction,modifier=Modifier.fillMaxWidth().height(34.dp),
   colors=ButtonDefaults.buttonColors(
    containerColor=if(label=="Open")Card2 else R2Red,
    contentColor=if(label=="Open")Ink else Color.White),
   shape=RoundedCornerShape(50),
   contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){
   Text(label,fontWeight=FontWeight.SemiBold,fontSize=12.sp)}}}

// Collapsible Profile section header — keeps Profile professional
// without removing any working feature.
@Composable fun ProfileSection(title:String,subtitle:String,expanded:Boolean,
 onToggle:()->Unit){
 Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(22.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(22.dp))
  .clickable{onToggle()}.padding(horizontal=18.dp,vertical=15.dp),
  verticalAlignment=Alignment.CenterVertically){
  Column(Modifier.weight(1f)){
   Text(title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
   Text(subtitle,color=Dim,fontSize=12.sp,
    modifier=Modifier.padding(top=2.dp))}
  val rot by animateFloatAsState(if(expanded)180f else 0f,
   tween(260),label="chev")
  Icon(Icons.Filled.KeyboardArrowDown,
   if(expanded)"Collapse" else "Expand",tint=Dim,
   modifier=Modifier.size(24.dp).graphicsLayer(rotationZ=rot))}}


// Install diagnostics: the exact phone settings that can silently block
// one-tap install, shown honestly with a direct fix button for each.
@Composable fun InstallDiagnosticsCard(){
 val ctx=LocalContext.current
 var refresh by remember{mutableStateOf(0)}
 val unknownOk=remember(refresh){Build.VERSION.SDK_INT<26||
  ctx.packageManager.canRequestPackageInstalls()}
 val notifOk=remember(refresh){Build.VERSION.SDK_INT<33||
  ContextCompat.checkSelfPermission(ctx,Manifest.permission.POST_NOTIFICATIONS)==
   PackageManager.PERMISSION_GRANTED}
 val fsiOk=remember(refresh){if(Build.VERSION.SDK_INT>=34)
  try{ctx.getSystemService(NotificationManager::class.java)
   .canUseFullScreenIntent()}catch(e:Exception){false} else true}
 val batteryOk=remember(refresh){try{
  ctx.getSystemService(PowerManager::class.java)
   .isIgnoringBatteryOptimizations(ctx.packageName)}catch(e:Exception){false}}
 fun open(intent:Intent){try{ctx.startActivity(intent
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}catch(e:Exception){
   Toast.makeText(ctx,"Could not open that settings screen on this phone.",
    Toast.LENGTH_LONG).show()};refresh++}
 Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)
  .clip(RoundedCornerShape(20.dp)).background(Card)
  .border(1.dp,Line,RoundedCornerShape(20.dp)).padding(16.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.Filled.VerifiedUser,"Install check",tint=R2Red,
    modifier=Modifier.size(20.dp))
   Text("  Install check",color=Ink,fontWeight=FontWeight.SemiBold,
    fontSize=15.sp,maxLines=1)
   Spacer(Modifier.weight(1f))
   TextButton(onClick={refresh++}){
    Text("Re-check",color=R2Red,fontSize=12.sp)}}}
  Text("One tap on Install/Update downloads, checks the file and opens "+
   "Android's install screen by itself. These phone settings decide "+
   "whether Android allows that:",
   color=Dim,fontSize=12.sp,modifier=Modifier.padding(top=4.dp))
  DiagLine("Install apps permission",unknownOk,
   if(unknownOk)"Allowed — installer can open"
   else "NOT allowed — Android will block every install"){
   open(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
    Uri.parse("package:"+ctx.packageName)))}
  DiagLine("Notifications",notifOk,
   if(notifOk)"Allowed — ready-to-install alert can show"
   else "Off — background downloads finish silently; open R2 Store and the installer opens"){
   open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    .putExtra(Settings.EXTRA_APP_PACKAGE,ctx.packageName))}
  if(Build.VERSION.SDK_INT>=34)DiagLine("Full-screen install alert",fsiOk,
   if(fsiOk)"Allowed — installer can appear over other apps"
   else "Not allowed by Android — you get a notification to tap instead"){
   open(Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT",
    Uri.parse("package:"+ctx.packageName)))}
  DiagLine("Battery unrestricted",batteryOk,
   if(batteryOk)"R2 Store can finish downloads in the background"
   else "Battery saver may pause long downloads in the background"){
   open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))}}}
@Composable fun DiagLine(label:String,ok:Boolean,detail:String,onFix:()->Unit){
 Row(Modifier.fillMaxWidth().padding(top=10.dp),
  verticalAlignment=Alignment.CenterVertically){
  Icon(if(ok)Icons.Filled.CheckCircle else Icons.Filled.Warning,label,
   tint=if(ok)Green else Color(0xFFFF9F0A),modifier=Modifier.size(18.dp))
  Column(Modifier.weight(1f).padding(start=9.dp)){
   Text(label,color=Ink,fontSize=13.sp,fontWeight=FontWeight.SemiBold,
    maxLines=1,overflow=TextOverflow.Ellipsis)
   Text(detail,color=Dim,fontSize=11.sp,maxLines=2,
    overflow=TextOverflow.Ellipsis)}
  if(!ok)OutlinedButton(onClick=onFix,shape=RoundedCornerShape(50),
   contentPadding=PaddingValues(horizontal=12.dp,vertical=4.dp)){
   Text("Fix",color=Ink,fontSize=12.sp)}}}
