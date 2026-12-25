package com.m7mdov.hifzi.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.Quran
import com.m7mdov.hifzi.data.ar
import kotlin.math.PI
import kotlin.math.sin

val ProgressStyles = listOf("شريط", "حلقة", "موجة", "نقاط السور", "مراحل")

fun pct(f: Float): String = "${(f * 100).toInt().ar()}٪"

/** الأشكال الخمسة لشريط التقدم — القيم المتحركة بتتقرا في مرحلة الرسم بس */
@Composable
fun ProgressView(style: Int, fraction: Float, memorized: List<Int>, modifier: Modifier = Modifier, live: Boolean = true) {
    val motion = LocalGlass.current.motion
    val f = animateFloatAsState(fraction.coerceIn(0f, 1f), if (motion) tween<Float>(600, easing = FastOutSlowInEasing) else snap<Float>(), label = "p")
    when (style) {
        1 -> Box(modifier, contentAlignment = Alignment.Center) { RingProgress(f, size = 150.dp) }
        2 -> Box(modifier, contentAlignment = Alignment.Center) { WaveProgress(f, live && motion && LocalGlass.current.rich) }
        3 -> DotsProgress(memorized, fraction, modifier)
        4 -> StepsProgress(f, modifier)
        else -> BarProgress(f, modifier)
    }
}

@Composable
fun BarProgress(f: State<Float>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(p.hairline, cornerRadius = r)
            val v = f.value
            val w = (size.width * v).coerceAtLeast(if (v > 0f) size.height else 0f)
            if (w > 0f) {
                val left = size.width - w // بيتملى من اليمين
                drawRoundRect(Brush.horizontalGradient(listOf(p.gold, p.primary), startX = left, endX = size.width), Offset(left, 0f), Size(w, size.height), r)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(pct(f.value), style = T.footnote, color = p.text2)
    }
}

@Composable
fun RingProgress(f: State<Float>, modifier: Modifier = Modifier, size: Dp = 120.dp, showText: Boolean = true) {
    val p = LocalPalette.current
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val st = this.size.minDimension * .1f
            val tl = Offset(st / 2, st / 2)
            val s = Size(this.size.width - st, this.size.height - st)
            drawArc(p.hairline, 0f, 360f, false, tl, s, style = Stroke(st))
            drawArc(Brush.sweepGradient(listOf(p.primary, p.gold, p.primary)), -90f, 360f * f.value, false, tl, s, style = Stroke(st, cap = StrokeCap.Round))
        }
        if (showText) Text(pct(f.value), color = p.text, fontSize = (size.value / 5.5f).sp, style = T.headline)
    }
}

@Composable
fun WaveProgress(f: State<Float>, animate: Boolean) {
    val p = LocalPalette.current
    val ph: State<Float> = if (animate) rememberInfiniteTransition(label = "w")
        .animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "ph")
    else remember { mutableFloatStateOf(1f) }
    val path = remember { Path() }
    val circle = remember { Path() }
    Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            circle.reset(); circle.addOval(Rect(0f, 0f, w, h))
            drawCircle(p.hairline)
            val level = h * (1 - f.value)
            clipPath(circle) {
                for (layer in 0..1) {
                    path.reset(); path.moveTo(0f, h)
                    var x = 0f
                    while (x <= w) { path.lineTo(x, level + sin((x / w) * 3f * PI.toFloat() + ph.value + layer * 1.6f) * h * .03f); x += 10f }
                    path.lineTo(w, h); path.close()
                    drawPath(path, if (layer == 0) p.gold.copy(alpha = .55f) else p.primary.copy(alpha = .85f))
                }
            }
        }
        Text(pct(f.value), style = T.title2, color = if (f.value > .55f) p.onPrimary else p.text)
    }
}

/** ١١٤ نقطة = ١١٤ سورة بترتيب الخطة */
@Composable
fun DotsProgress(memorized: List<Int>, fraction: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val cols = 19; val rows = 6
            val cw = size.width / cols; val ch = size.height / rows
            val r = minOf(cw, ch) * .36f
            Quran.planOrder.forEachIndexed { i, n ->
                val v = memorized[n - 1].toFloat() / Quran.surah(n).ayahs
                val c = Offset(size.width - (i % cols + .5f) * cw, (i / cols + .5f) * ch)
                drawCircle(p.hairline, r, c)
                if (v > 0f) drawArc(if (v >= 1f) p.primary else p.gold, -90f, 360f * v, true, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))
            }
        }
        Text("${memorized.indices.count { memorized[it] >= Quran.surah(it + 1).ayahs }.ar()} من ١١٤ سورة · ${pct(fraction)}", style = T.footnote, color = p.text2)
    }
}

@Composable
fun StepsProgress(f: State<Float>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val steps = 30
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(44.dp)) {
            val gap = 4f
            val w = (size.width - gap * (steps - 1)) / steps
            val filled = f.value * steps
            for (i in 0 until steps) {
                val x = size.width - (i + 1) * w - i * gap
                val hh = size.height * (.45f + .55f * (i + 1) / steps)
                val y = size.height - hh
                drawRoundRect(p.hairline, Offset(x, y), Size(w, hh), CornerRadius(w / 2))
                val part = (filled - i).coerceIn(0f, 1f)
                if (part > 0f) drawRoundRect(p.primary, Offset(x, y + hh * (1 - part)), Size(w, hh * part), CornerRadius(w / 2))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("${pct(f.value)} · المرحلة ${((f.value * steps).toInt() + 1).coerceAtMost(steps).ar()} من ٣٠", style = T.footnote, color = p.text2)
    }
}
