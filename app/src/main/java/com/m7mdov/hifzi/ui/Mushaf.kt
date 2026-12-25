package com.m7mdov.hifzi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*

private var familyCache: FontFamily? = null

@Composable
fun quranFamily(): FontFamily {
    val ctx = LocalContext.current
    return familyCache ?: FontFamily(androidx.compose.ui.text.font.Typeface(Quran.quranFont(ctx))).also { familyCache = it }
}

fun ayahMark(n: Int) = " \uFD3F${n.ar()}\uFD3E "
const val BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"

/** طريقة عرض الصفحة: قراءة عادية، أو ورد (الآيات المطلوبة واضحة والباقي باهت، ومع إمكانية الإخفاء للاختبار) */
@Immutable
data class PageMode(val targets: Set<AyahRef> = emptySet(), val hideTargets: Boolean = false) {
    val isWird get() = targets.isNotEmpty()
}

/**
 * صفحة مصحف (طبقة المحتوى: ورق معتم بظل حقيقي — مفيش زجاج هنا).
 * النص كامل بالرسم العثماني، وكل آية قابلة للضغط.
 */
@Composable
fun MushafPage(
    page: Int,
    favKeys: Set<AyahRef>,
    fontSize: Int,
    mode: PageMode,
    modifier: Modifier = Modifier,
    onAyahTap: (AyahRef) -> Unit
) {
    val p = LocalPalette.current
    val segments = remember(page) { Quran.segments(page) }
    Column(
        modifier
            .shadow(3.dp, RoundedCornerShape(22.dp))
            .background(p.surface, RoundedCornerShape(22.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text("سورة ${Quran.surah(segments.last().surah).name}", style = T.caption, color = p.text3, modifier = Modifier.weight(1f))
            Text("الجزء ${Quran.juzOfPage(page).ar()}", style = T.caption, color = p.text3)
        }
        Spacer(Modifier.height(8.dp))
        segments.forEach { seg ->
            if (seg.fromAyah == 1) {
                SurahBanner(seg.surah)
                if (seg.surah != 1 && seg.surah != 9) {
                    Text(BASMALA, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        style = TextStyle(fontFamily = quranFamily(), fontSize = fontSize.sp, color = p.ayah, textAlign = TextAlign.Center))
                }
            }
            SegmentText(seg, favKeys, fontSize, mode, onAyahTap)
        }
        Spacer(Modifier.height(10.dp))
        Text(page.ar(), style = T.footnote, color = p.text3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SurahBanner(s: Int) {
    val p = LocalPalette.current
    Box(
        Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .background(p.primary.copy(alpha = if (p.isDark) .16f else .08f), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("سورة ${Quran.surah(s).name}", style = TextStyle(fontFamily = quranFamily(), fontSize = 22.sp, color = p.primary))
    }
}

@Composable
private fun SegmentText(seg: PageSegment, favKeys: Set<AyahRef>, fontSize: Int, mode: PageMode, onTap: (AyahRef) -> Unit) {
    val p = LocalPalette.current
    val fam = quranFamily()
    // مفتاح خفيف للحالات اللي بتأثر على الشكل بس — عشان النص ما يتبنيش من جديد من غير داعي
    val flags = remember(seg, favKeys, mode) {
        IntArray(seg.toAyah - seg.fromAyah + 1) { i ->
            val r = AyahRef(seg.surah, seg.fromAyah + i)
            (if (r in favKeys) 1 else 0) or (if (r in mode.targets) 2 else 0)
        }.toList()
    }
    val annotated = remember(seg, flags, mode.isWird, mode.hideTargets, p) {
        buildAnnotatedString {
            for (i in 0..(seg.toAyah - seg.fromAyah)) {
                val n = seg.fromAyah + i
                val f = flags[i]
                val target = (f and 2) != 0
                val fav = (f and 1) != 0
                val color = when {
                    mode.isWird && target && mode.hideTargets -> Color.Transparent
                    mode.isWird && !target -> p.text3.copy(alpha = .55f)
                    else -> p.ayah
                }
                val bg = when { mode.isWird && target -> p.wird; fav -> p.fav; else -> Color.Unspecified }
                pushStringAnnotation("a", n.toString())
                withStyle(SpanStyle(color = color, background = bg)) { append(Quran.text(AyahRef(seg.surah, n))) }
                withStyle(SpanStyle(color = if (mode.isWird && !target) p.gold.copy(alpha = .5f) else p.gold, background = bg)) { append(ayahMark(n)) }
                pop()
            }
        }
    }
    val style = remember(fam, fontSize) {
        TextStyle(fontFamily = fam, fontSize = fontSize.sp, lineHeight = (fontSize * 2.05f).sp,
            textAlign = TextAlign.Justify, textDirection = TextDirection.Rtl)
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        annotated, style = style, onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth().pointerInput(annotated) {
            detectTapGestures { pos ->
                val l = layout ?: return@detectTapGestures
                val off = l.getOffsetForPosition(pos)
                annotated.getStringAnnotations("a", off, off).firstOrNull()?.item?.toIntOrNull()?.let { onTap(AyahRef(seg.surah, it)) }
            }
        }
    )
}
