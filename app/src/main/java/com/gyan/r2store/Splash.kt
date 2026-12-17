package com.gyan.r2store

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Original R2 splash, inspired only by the general idea Gyan showed:
// a small blue-green pill rises from the bottom, morphs and expands to
// fill the screen, then the R2 bag logo + "R2 Store / Apps by Gyan"
// appear in the centre and home loads. Short (~1.4s), tap to skip,
// no branding or artwork copied from the reference app.
@Composable
fun SplashGate(content: @Composable () -> Unit) {
 var done by remember { mutableStateOf(false) }
 if (done) {
  content()
  return
 }
 val expand = remember { Animatable(0f) }   // pill -> full screen
 val logo = remember { Animatable(0f) }     // logo fade/scale in
 val fadeOut = remember { Animatable(1f) }  // whole splash out
 LaunchedEffect(Unit) {
  expand.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
  launch { logo.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
  delay(560)
  fadeOut.animateTo(0f, tween(260))
  done = true
 }
 Box(Modifier.fillMaxSize().background(Color.Black)
  .alpha(fadeOut.value)
  .clickable { done = true }) {
  val cfg = LocalConfiguration.current
  val w = cfg.screenWidthDp.toFloat()
  val h = cfg.screenHeightDp.toFloat()
  val t = expand.value
  // Pill starts small near the bottom, rises and morphs to full screen.
  val pillW = (64f + (w - 64f) * t).dp
  val pillH = (64f + (h - 64f) * t).dp
  val corner = (32f * (1f - t)).dp
  val rise = ((1f - t) * (h * 0.30f)).dp
  Box(Modifier.align(Alignment.Center).offset(y = rise)
   .width(pillW).height(pillH)
   .clip(RoundedCornerShape(corner))
   .background(Brush.linearGradient(listOf(
    Color(0xFF0A2A5E), Color(0xFF04121F), Color(0xFF06382B)))))
  if (logo.value > 0f) {
   Column(Modifier.align(Alignment.Center)
    .alpha(logo.value)
    .scale(0.86f + 0.14f * logo.value),
    horizontalAlignment = Alignment.CenterHorizontally) {
    R2BagLogo(104)
    Spacer(Modifier.height(18.dp))
    Text("R2 Store", color = Color.White, fontSize = 34.sp,
     fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(4.dp))
    Text("Apps by Gyan", color = Color(0xFFBFE3FF), fontSize = 15.sp,
     fontWeight = FontWeight.Medium)
   }
  }
 }
}

// The same bag as the launcher icon, drawn with Canvas.
@Composable
fun R2BagLogo(sizeDp: Int) {
 Box(Modifier.size(sizeDp.dp)) {
  Canvas(Modifier.fillMaxSize()) {
   val u = size.minDimension / 108f
   // handle
   drawArc(color = Color.White,
    startAngle = 180f, sweepAngle = 180f, useCenter = false,
    topLeft = Offset(43f * u, 29f * u),
    size = Size(22f * u, 22f * u),
    style = Stroke(width = 5f * u, cap = StrokeCap.Round))
   drawLine(Color.White, Offset(43f * u, 40f * u),
    Offset(43f * u, 47f * u), strokeWidth = 5f * u, cap = StrokeCap.Round)
   drawLine(Color.White, Offset(65f * u, 40f * u),
    Offset(65f * u, 47f * u), strokeWidth = 5f * u, cap = StrokeCap.Round)
   // bag halves
   drawRoundRect(color = Color(0xFF0A84FF),
    topLeft = Offset(32f * u, 44f * u),
    size = Size(44f * u, 40f * u),
    cornerRadius = CornerRadius(10f * u, 10f * u))
   drawRect(color = Color(0xFF12B981),
    topLeft = Offset(54f * u, 44f * u),
    size = Size(12f * u, 40f * u))
   drawRoundRect(color = Color(0xFF12B981),
    topLeft = Offset(54f * u, 44f * u),
    size = Size(22f * u, 40f * u),
    cornerRadius = CornerRadius(10f * u, 10f * u))
   drawRect(color = Color(0xFF12B981),
    topLeft = Offset(54f * u, 44f * u),
    size = Size(12f * u, 40f * u))
  }
  Text("R2", color = Color.White, fontWeight = FontWeight.Bold,
   fontSize = (sizeDp * 0.30f).sp,
   modifier = Modifier.align(Alignment.Center)
    .offset(y = (sizeDp * 0.10f).dp))
 }
}
