package com.m7mdov.hifzi.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun copyText(ctx: Context, t: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("حفظي", t))
    Toast.makeText(ctx, "اتنسخ", Toast.LENGTH_SHORT).show()
}

/** شيت: خلفية مرفوعة شبه معتمة (الشيت شباك منفصل فمفيش blur حقيقي — بديل نظيف) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = p.glassSolid,
        contentColor = p.text,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = .35f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), content = content)
    }
}

@Composable
fun AyahQuote(r: AyahRef, size: Int = 22, maxHeight: Int = 200) {
    val p = LocalPalette.current
    Text(
        Quran.text(r) + ayahMark(r.ayah),
        modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight.dp).verticalScroll(rememberScrollState())
            .background(p.surface, RoundedCornerShape(16.dp)).padding(14.dp),
        style = TextStyle(fontFamily = quranFamily(), fontSize = size.sp, lineHeight = (size * 2).sp, color = p.ayah,
            textAlign = TextAlign.Center, textDirection = TextDirection.Rtl)
    )
}

@Composable
fun TafsirSheet(ref: AyahRef, defaultSource: String, isFav: Boolean, onToggleFav: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var src by remember { mutableIntStateOf(if (defaultSource == "muyassar") 1 else 0) }
    val sources = listOf("ibnkathir", "muyassar")
    val text by produceState<String?>(null, src, ref) {
        value = null
        value = withContext(Dispatchers.IO) { Quran.tafsir(ctx, sources[src], ref) }
    }
    AppSheet(onDismiss) {
        Text("سورة ${Quran.surah(ref.surah).name} · الآية ${ref.ayah.ar()}", style = T.headline, color = p.primary)
        Spacer(Modifier.height(10.dp))
        AyahQuote(ref)
        Spacer(Modifier.height(12.dp))
        Segmented(listOf("تفسير ابن كثير", "التفسير الميسر"), src, Modifier.fillMaxWidth()) { src = it }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 380.dp).verticalScroll(rememberScrollState())) {
            val t = text
            when {
                t == null -> CircularProgressIndicator(color = p.primary, modifier = Modifier.align(Alignment.Center))
                t.isBlank() -> Text("التفسير ده مش موجود للآية دي في البيانات اللي اتحمّلت وقت البناء. جرّب التفسير التاني، أو شغّل البناء تاني على جت هب.", style = T.callout, color = p.text2)
                else -> Text(t, style = T.body.copy(lineHeight = 30.sp), color = p.text, textAlign = TextAlign.Justify)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetAction(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (isFav) "في آياتي" else "أثّرت فيّا", primary = !isFav, onClick = onToggleFav)
            SheetAction(Icons.Filled.Share, "نسخ") { copyText(ctx, "${Quran.text(ref)} [${Quran.surah(ref.surah).name}: ${ref.ayah.ar()}]") }
        }
    }
}

/** زرار داخل المحتوى/الشيت (معتم مش زجاج) — بحالة ضغط */
@Composable
fun SheetAction(icon: ImageVector?, text: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp))
            .background(if (primary) p.primary else p.hairline)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = if (primary) p.onPrimary else p.primary, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = T.headline, color = if (primary) p.onPrimary else p.text)
    }
}

@Composable
fun ActionRow(icon: ImageVector, text: String, destructive: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (destructive) p.danger else p.primary)
        Spacer(Modifier.width(14.dp))
        Text(text, style = T.body, color = if (destructive) p.danger else p.text)
    }
}

@Composable
fun AyahActionsSheet(
    ref: AyahRef, isFav: Boolean, isMemorized: Boolean,
    onToggleFav: () -> Unit, onTafsir: () -> Unit, onMemorize: () -> Unit, onUnmark: () -> Unit, onDismiss: () -> Unit
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    AppSheet(onDismiss) {
        Text("سورة ${Quran.surah(ref.surah).name} · الآية ${ref.ayah.ar()}", style = T.headline, color = p.primary)
        Spacer(Modifier.height(10.dp))
        AyahQuote(ref)
        Spacer(Modifier.height(10.dp))
        ActionRow(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (isFav) "شيلها من آياتي" else "الآية دي أثّرت فيّا", onClick = onToggleFav)
        ActionRow(Icons.Filled.Info, "التفسير (ابن كثير / الميسر)", onClick = onTafsir)
        if (isMemorized) ActionRow(Icons.Filled.Clear, "إلغاء الحفظ من الآية دي", destructive = true, onClick = onUnmark)
        else ActionRow(Icons.Filled.CheckCircle, "علّمها محفوظة (هي واللي قبلها في السورة)", onClick = onMemorize)
        ActionRow(Icons.Filled.Share, "نسخ الآية") { copyText(ctx, Quran.text(ref)) }
    }
}

@Composable
fun SurahPickerSheet(onDismiss: () -> Unit, highlight: List<Int> = emptyList(), onPick: (Surah) -> Unit) {
    val p = LocalPalette.current
    var q by remember { mutableStateOf("") }
    AppSheet(onDismiss) {
        Text("فهرس السور", style = T.title3, color = p.text)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("ابحث باسم السورة أو رقمها") }, singleLine = true, shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(8.dp))
        val list = remember(q, highlight) {
            Quran.surahs.filter { q.isBlank() || it.name.contains(q.trim()) || it.n.toString() == q.trim() || it.n.ar() == q.trim() }
                .sortedBy { if (it.n in highlight) 0 else 1 }
        }
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            items(list, key = { it.n }, contentType = { "s" }) { s ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (s.n in highlight) p.wird else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onPick(s) }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(p.hairline), contentAlignment = Alignment.Center) {
                        Text(s.n.ar(), style = T.footnote, color = p.text)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("سورة ${s.name}", style = T.body, color = p.text, modifier = Modifier.weight(1f))
                    Text("صفحة ${Quran.surahStartPage(s.n).ar()} · ${s.ayahs.ar()} آية", style = T.footnote, color = p.text2)
                }
                HorizontalDivider(Modifier.padding(start = 54.dp), thickness = 0.5.dp, color = p.hairline)
            }
        }
    }
}

@Composable
fun GoToPageSheet(current: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    val p = LocalPalette.current
    var v by remember { mutableFloatStateOf(current.toFloat()) }
    AppSheet(onDismiss) {
        Text("روح لصفحة", style = T.title3, color = p.text)
        Spacer(Modifier.height(10.dp))
        val pg = v.toInt().coerceIn(1, Quran.PAGES)
        Text("صفحة ${pg.ar()} · سورة ${Quran.surah(Quran.firstSurahOnPage(pg)).name} · الجزء ${Quran.juzOfPage(pg).ar()}", style = T.headline, color = p.primary)
        Slider(v, { v = it }, valueRange = 1f..Quran.PAGES.toFloat(), colors = SliderDefaults.colors(thumbColor = p.primary, activeTrackColor = p.primary))
        SheetAction(null, "افتح الصفحة", Modifier.fillMaxWidth(), primary = true) { onGo(pg) }
    }
}

@Composable
fun AddFavoriteSheet(presetSurahs: List<Int>, onSave: (AyahRef, String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var surah by remember { mutableStateOf(Quran.surah(presetSurahs.firstOrNull() ?: 1)) }
    var ayah by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val ref = AyahRef(surah.n, ayah.coerceIn(1, surah.ayahs))
    AppSheet(onDismiss) {
        Text("سجّل آية أثّرت فيك", style = T.title3, color = p.text)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SheetAction(Icons.Filled.List, "سورة ${surah.name}", Modifier.weight(1f)) { picking = true }
            Spacer(Modifier.width(8.dp))
            SheetAction(Icons.Filled.KeyboardArrowRight, "") { ayah = (ayah - 1).coerceAtLeast(1) }
            Text(ayah.ar(), style = T.title3, color = p.primary, modifier = Modifier.padding(horizontal = 10.dp))
            SheetAction(Icons.Filled.KeyboardArrowLeft, "") { ayah = (ayah + 1).coerceAtMost(surah.ayahs) }
        }
        if (surah.ayahs > 1) Slider(ayah.toFloat(), { ayah = it.toInt().coerceIn(1, surah.ayahs) }, valueRange = 1f..surah.ayahs.toFloat(),
            colors = SliderDefaults.colors(thumbColor = p.primary, activeTrackColor = p.primary))
        AyahQuote(ref, size = 21, maxHeight = 180)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = { Text("ليه أثّرت فيك؟ (اختياري)") }, shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(12.dp))
        SheetAction(Icons.Filled.Favorite, "حفظ في آياتي", Modifier.fillMaxWidth(), primary = true) { onSave(ref, note) }
    }
    if (picking) SurahPickerSheet({ picking = false }, presetSurahs) { surah = it; ayah = 1; picking = false }
}

@Composable
fun CrashDialog(text: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حصلت مشكلة المرة اللي فاتت") },
        text = {
            Column {
                Text("انسخ التقرير ده وابعتهولي عشان أصلّح المشكلة بالظبط:", style = T.callout)
                Spacer(Modifier.height(8.dp))
                Text(text.take(3000), style = T.caption, modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()))
            }
        },
        confirmButton = { TextButton({ copyText(ctx, text); onDismiss() }) { Text("نسخ التقرير") } },
        dismissButton = { TextButton(onDismiss) { Text("إغلاق") } }
    )
}
