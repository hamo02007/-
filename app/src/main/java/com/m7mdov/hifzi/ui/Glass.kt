package com.m7mdov.hifzi.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt

/** حالة الـ blur المشتركة (منطقة أخذ عينات واحدة للتطبيق كله = GlassEffectContainer) */
val LocalHaze = staticCompositionLocalOf<HazeState?> { null }

/** blur = زجاج حقيقي؛ rich = حبيبات؛ opaque = تقليل الشفافية؛ motion = حركة */
@Immutable
data class GlassConfig(val blur: Boolean = true, val rich: Boolean = true, val opaque: Boolean = false, val motion: Boolean = true)
val LocalGlass = staticCompositionLocalOf { GlassConfig() }

/**
 * سطح زجاجي للطبقة العائمة بس (شريط التبويب، الأشرطة، الأزرار العائمة).
 * - blur حقيقي للي وراه (Haze) + تلوين خفيف حسب الوضع الفاتح/الغامق
 * - حافة ضوء متدرجة: أقوى فوق-يسار وتحت-يمين (مش حافة بيضا موحّدة)
 * - لمعة علوية + خط رفيع للتعريف (hairline)
 * - prominent = الأكشن الأساسي: معتم بلون أساسي (glassProminent)
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    prominent: Boolean = false,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalPalette.current
    val cfg = LocalGlass.current
    val haze = LocalHaze.current
    val fill = when {
        prominent -> Modifier.background(p.primary)
        cfg.opaque || haze == null || !cfg.blur -> Modifier.background(p.glassSolid)
        else -> Modifier.hazeEffect(
            state = haze,
            style = HazeStyle(backgroundColor = p.bg, tint = HazeTint(p.glassTint), blurRadius = 24.dp)
        ) { noiseFactor = if (cfg.rich) 0.07f else 0f }
    }
    Box(
        modifier
            .shadow(10.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .16f))
            .clip(shape)
            .then(fill)
            .glassRim(shape, p.isDark, prominent),
        contentAlignment = contentAlignment,
        content = content
    )
}

private fun Modifier.glassRim(shape: Shape, dark: Boolean, prominent: Boolean): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val sw = 1.dp.toPx()
    val hi = if (dark) .42f else .85f
    val rim = Brush.linearGradient(
        0f to Color.White.copy(alpha = hi), .35f to Color.White.copy(alpha = .06f),
        .7f to Color.White.copy(alpha = .05f), 1f to Color.White.copy(alpha = hi * .55f),
        start = Offset.Zero, end = Offset(size.width, size.height)
    )
    val sheen = Brush.verticalGradient(0f to Color.White.copy(alpha = if (prominent) .18f else if (dark) .10f else .30f), .45f to Color.Transparent)
    val hairline = Color.Black.copy(alpha = if (dark) .35f else .08f)
    onDrawWithContent {
        drawOutline(outline, sheen)
        drawContent()
        drawOutline(outline, hairline, style = Stroke(sw * .6f))
        drawOutline(outline, rim, style = Stroke(sw))
    }
}

/** ضغطة تفاعلية (interactive): تصغير وارتداد — في مرحلة الرسم بس */
@Composable
private fun pressScale(src: MutableInteractionSource, motion: Boolean): State<Float> {
    val pressed by src.collectIsPressedAsState()
    return animateFloatAsState(if (pressed && motion) .94f else 1f, spring(dampingRatio = .5f, stiffness = 700f), label = "press")
}

@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    prominent: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val sc = pressScale(src, LocalGlass.current.motion)
    val haptic = LocalHapticFeedback.current
    GlassSurface(
        modifier
            .graphicsLayer { scaleX = sc.value; scaleY = sc.value }
            .heightIn(min = 44.dp)
            .clickable(src, null, role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
        prominent = prominent
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val c = if (prominent) p.onPrimary else p.text
            if (icon != null) { Icon(icon, null, tint = if (prominent) p.onPrimary else p.primary, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
            Text(text, style = T.headline, color = c, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    prominent: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val sc = pressScale(src, LocalGlass.current.motion)
    GlassSurface(
        modifier.size(size)
            .graphicsLayer { scaleX = sc.value; scaleY = sc.value }
            .semantics { contentDescription = description }
            .clickable(src, null, role = Role.Button, onClick = onClick),
        prominent = prominent
    ) {
        Icon(icon, null, tint = tint ?: if (prominent) p.onPrimary else p.text, modifier = Modifier.size(size * .46f))
    }
}

/** تدرّج تحت/فوق الأشرطة عشان المحتوى يدوب تحتها بدل ما يقف (scroll edge effect) */
@Composable
fun EdgeFade(top: Boolean, height: Dp, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier.fillMaxWidth().height(height).background(
            Brush.verticalGradient(if (top) listOf(p.bg.copy(alpha = .92f), Color.Transparent) else listOf(Color.Transparent, p.bg.copy(alpha = .92f)))
        )
    )
}

@Immutable
data class TabItem(val label: String, val icon: ImageVector)

/**
 * شريط التبويب العائم:
 * - كبسولة زجاج محايدة؛ التبويب المختار بس بيتلوّن (الأيقونة والاسم) + فقاعة خفيفة بتتنقل (morph)
 * - بيدعم السحب على الشريط
 * - بيصغر لما تنزل في السكرول (tabBarMinimizeBehavior.onScrollDown)
 */
@Composable
fun GlassTabBar(
    items: List<TabItem>,
    selected: Int,
    minimized: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    val p = LocalPalette.current
    val motion = LocalGlass.current.motion
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var widthPx by remember { mutableIntStateOf(0) }
    val n = items.size
    val itemW = if (widthPx == 0) 0f else widthPx.toFloat() / n
    var dragX by remember { mutableStateOf<Float?>(null) }
    val target = dragX ?: (if (rtl) (n - 1 - selected) * itemW else selected * itemW)
    val x = animateFloatAsState(target, if (dragX != null || !motion) snap<Float>() else spring<Float>(dampingRatio = .7f, stiffness = 420f), label = "x")
    val hover = dragX?.let { d -> if (itemW <= 0f) null else ((d + itemW / 2) / itemW).toInt().coerceIn(0, n - 1).let { if (rtl) n - 1 - it else it } }
    val h by animateDpAsState(if (minimized) 52.dp else 64.dp, if (motion) spring<Dp>(stiffness = 500f) else snap<Dp>(), label = "h")

    GlassSurface(
        modifier.fillMaxWidth().height(h).onSizeChanged { widthPx = it.width }
            .pointerInput(n, rtl, widthPx) {
                val iw = if (widthPx == 0) 1f else widthPx.toFloat() / n
                val maxX = (widthPx - iw).coerceAtLeast(0f)
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragX = (o.x - iw / 2).coerceIn(0f, maxX) },
                    onDragEnd = {
                        val vi = (((dragX ?: 0f) + iw / 2) / iw).toInt().coerceIn(0, n - 1)
                        dragX = null
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelect(if (rtl) n - 1 - vi else vi)
                    },
                    onDragCancel = { dragX = null }
                ) { ch, dx -> ch.consume(); dragX = ((dragX ?: 0f) + dx).coerceIn(0f, maxX) }
            },
        contentAlignment = Alignment.TopStart
    ) {
        if (itemW > 0f) {
            Box(
                Modifier.align(AbsoluteAlignment.CenterLeft)
                    .absoluteOffset { IntOffset(x.value.roundToInt(), 0) }
                    .width(with(density) { itemW.toDp() }).fillMaxHeight()
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(p.primary.copy(alpha = if (p.isDark) .18f else .11f))
            )
        }
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, it ->
                val active = (hover ?: selected) == i
                val sc = animateFloatAsState(if (active && motion) 1.1f else 1f, spring(dampingRatio = .45f, stiffness = 500f), label = "sc")
                val c = if (active) p.primary else p.text2
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .semantics { contentDescription = it.label }
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(i)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(it.icon, null, tint = c, modifier = Modifier.size(23.dp).graphicsLayer { scaleX = sc.value; scaleY = sc.value })
                    if (!minimized) Text(it.label, style = T.caption2, color = c, maxLines = 1)
                }
            }
        }
    }
}

/** تحكم مقسّم (بتاع المحتوى، مش زجاج): مسار ممتلئ + إبهام فاتح مرفوع */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val motion = LocalGlass.current.motion
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var w by remember { mutableIntStateOf(0) }
    val n = options.size
    val iw = if (w == 0) 0f else w.toFloat() / n
    val x = animateFloatAsState(if (rtl) (n - 1 - selected) * iw else selected * iw,
        if (motion) spring<Float>(dampingRatio = .8f, stiffness = 500f) else snap<Float>(), label = "seg")
    val density = LocalDensity.current
    Box(modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(p.hairline).onSizeChanged { w = it.width }) {
        if (iw > 0) Box(
            Modifier.align(AbsoluteAlignment.CenterLeft).absoluteOffset { IntOffset(x.value.roundToInt(), 0) }
                .width(with(density) { iw.toDp() }).fillMaxHeight().padding(3.dp)
                .shadow(2.dp, RoundedCornerShape(9.dp)).background(p.surface, RoundedCornerShape(9.dp))
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, s ->
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) { Text(s, style = T.footnote, color = if (i == selected) p.text else p.text2, maxLines = 1) }
            }
        }
    }
}

/** مجموعة أزرار عائمة بتتفتح وتتقفل (Floating action cluster) */
@Composable
fun FabCluster(
    open: Boolean,
    actions: List<Triple<ImageVector, String, () -> Unit>>,
    modifier: Modifier = Modifier,
    toggleIcon: ImageVector,
    onToggle: () -> Unit
) {
    val p = LocalPalette.current
    val motion = LocalGlass.current.motion
    val rot by animateFloatAsState(if (open) 45f else 0f, if (motion) spring<Float>(dampingRatio = .5f, stiffness = 500f) else snap<Float>(), label = "r")
    Column(modifier, horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        actions.forEachIndexed { i, (icon, label, act) ->
            AnimatedVisibility(
                open,
                enter = if (motion) fadeIn() + scaleIn(spring(dampingRatio = .55f, stiffness = 500f), initialScale = .5f) else fadeIn(),
                exit = fadeOut() + if (motion) scaleOut(targetScale = .5f) else fadeOut()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(icon, label, size = 48.dp, onClick = act)
                    Spacer(Modifier.width(8.dp))
                    GlassSurface(shape = RoundedCornerShape(14.dp)) {
                        Text(label, style = T.footnote, color = p.text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        }
        GlassIconButton(toggleIcon, if (open) "إغلاق" else "أدوات", size = 56.dp, prominent = true,
            modifier = Modifier.graphicsLayer { rotationZ = rot }, onClick = onToggle)
    }
}
