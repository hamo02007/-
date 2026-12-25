package com.m7mdov.hifzi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtDate(t: Long) = SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(Date(t)).arDigits()

/** كارت المحتوى: سطح معتم مرفوع بظل حقيقي (مش زجاج — حسب القاعدة) */
@Composable
fun ContentCard(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier.shadow(2.dp, RoundedCornerShape(22.dp)).background(p.surface, RoundedCornerShape(22.dp)).padding(padding),
        content = content
    )
}

fun statusLine(d: UserData): String {
    val done = d.wirdDone(); val total = d.wird.size
    return when {
        total == 0 -> "ختمت الخطة كلها"
        done >= total && total > d.wirdBase -> "سابق وردك ما شاء الله"
        done >= d.wirdBase && d.wirdBaseDone() >= d.wirdBase -> "خلّصت ورد النهاردة"
        else -> "فاضل ${(d.wirdBase - d.wirdBaseDone()).coerceAtLeast(0).ar()} آية"
    }
}

// ============================ الرئيسية ============================
@Composable
fun HomeContent(data: UserData, topPad: Dp, onOpenWird: () -> Unit, onTafsir: (AyahRef) -> Unit, onChangeStyle: () -> Unit) {
    val p = LocalPalette.current
    val overall = remember(data.memorized) { data.overall() }
    val daily = remember(data.day) { Quran.randomAyah(data.day.hashCode().toLong() * 31 + 7) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item(key = "title", contentType = "title") {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("السلام عليكم", style = T.largeTitle, color = p.text)
                Text(remember(data.day) { SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(Date()).arDigits() }, style = T.subhead, color = p.text2)
            }
        }
        item(key = "progress", contentType = "card") {
            ContentCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("تقدّمك في الحفظ", style = T.headline, color = p.text, modifier = Modifier.weight(1f))
                    Text("غيّر الشكل", style = T.subhead, color = p.primary,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onChangeStyle).padding(horizontal = 10.dp, vertical = 8.dp))
                }
                Spacer(Modifier.height(14.dp))
                ProgressView(data.settings.progressStyle, overall, data.memorized, Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat(data.totalAyahs().ar(), "آية من ٦٢٣٦")
                    Stat(data.completedSurahs().ar(), "سورة من ١١٤")
                    Stat(data.streak.ar(), "يوم متتالي")
                }
            }
        }
        item(key = "today", contentType = "card") {
            val f = rememberUpdatedState(if (data.wirdBase == 0) 1f else data.wirdBaseDone().toFloat() / data.wirdBase)
            ContentCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RingProgress(f, size = 84.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("ورد النهاردة", style = T.headline, color = p.text)
                        Text(quotaLabel(data.settings.quotaQ), style = T.footnote, color = p.text2)
                        data.wird.firstOrNull()?.let { Text("سورة ${Quran.surah(it.surah).name} · ${data.wirdPages().size.ar()} صفحة", style = T.footnote, color = p.gold) }
                        Text(statusLine(data), style = T.subhead, color = p.text)
                    }
                }
                Spacer(Modifier.height(14.dp))
                SheetAction(Icons.Filled.PlayArrow, "افتح صفحات ورد النهاردة", Modifier.fillMaxWidth(), primary = true, onClick = onOpenWird)
            }
        }
        item(key = "daily", contentType = "card") {
            ContentCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { onTafsir(daily) }) {
                Text("آية اليوم", style = T.headline, color = p.gold, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(8.dp))
                Text(Quran.text(daily) + ayahMark(daily.ayah), modifier = Modifier.fillMaxWidth(),
                    style = TextStyle(fontFamily = quranFamily(), fontSize = 24.sp, lineHeight = 46.sp, color = p.ayah, textAlign = TextAlign.Center, textDirection = TextDirection.Rtl))
                Spacer(Modifier.height(8.dp))
                Text("سورة ${Quran.surah(daily.surah).name} · رقمها ${daily.surah.ar()} · الآية ${daily.ayah.ar()} — اضغط للتفسير",
                    style = T.footnote, color = p.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Stat(v: String, l: String) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, style = T.title2, color = p.text)
        Text(l, style = T.caption, color = p.text2)
    }
}

@Composable
fun StylePickerSheet(data: UserData, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val overall = remember(data.memorized) { data.overall().coerceAtLeast(.35f) }
    AppSheet(onDismiss) {
        Text("شكل شريط التقدم", style = T.title3, color = p.text)
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(ProgressStyles, key = { i, _ -> i }) { i, name ->
                val sel = data.settings.progressStyle == i
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(if (sel) p.wird else p.surface).clickable { onPick(i) }.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(name + if (sel) "  ✓" else "", style = T.headline, color = p.text)
                    Spacer(Modifier.height(8.dp))
                    ProgressView(i, overall, data.memorized, Modifier.fillMaxWidth(), live = false)
                }
            }
        }
    }
}

// ============================ آياتي ============================
@Composable
fun FavoritesContent(data: UserData, topPad: Dp, onTafsir: (AyahRef) -> Unit, onEdit: (Favorite) -> Unit, onRemove: (AyahRef) -> Unit) {
    val p = LocalPalette.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "title") {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("ركن آياتي", style = T.largeTitle, color = p.text)
                Text("الآيات اللي أثّرت فيك · ${data.favorites.size.ar()} آية", style = T.subhead, color = p.text2)
            }
        }
        if (data.favorites.isEmpty()) item(key = "empty") {
            Text("لسه مفيش آيات هنا. اضغط على أي آية وانت بتقرأ واختار «أثّرت فيّا»، أو سجّلها يدوي من زرار +.",
                style = T.callout, color = p.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
        }
        items(data.favorites, key = { it.ref.key() }, contentType = { "fav" }) { f ->
            ContentCard(Modifier.fillMaxWidth()) {
                Text(Quran.text(f.ref) + ayahMark(f.ref.ayah), modifier = Modifier.fillMaxWidth(),
                    style = TextStyle(fontFamily = quranFamily(), fontSize = 22.sp, lineHeight = 44.sp, color = p.ayah, textAlign = TextAlign.Center, textDirection = TextDirection.Rtl))
                Spacer(Modifier.height(8.dp))
                Text("سورة ${Quran.surah(f.ref.surah).name} (${f.ref.surah.ar()}) · الآية ${f.ref.ayah.ar()} · ${fmtDate(f.date)}", style = T.footnote, color = p.gold)
                if (f.note.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(f.note, style = T.callout, color = p.text) }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetAction(Icons.Filled.Info, "التفسير") { onTafsir(f.ref) }
                    SheetAction(Icons.Filled.Edit, "ملاحظة") { onEdit(f) }
                    SheetAction(Icons.Filled.Delete, "حذف") { onRemove(f.ref) }
                }
            }
        }
    }
}

@Composable
fun NoteSheet(f: Favorite, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var note by remember(f) { mutableStateOf(f.note) }
    AppSheet(onDismiss) {
        Text("ملاحظتك على الآية", style = T.title3, color = p.text)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = { Text("اكتب اللي حسّيته") }, shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(12.dp))
        SheetAction(null, "حفظ", Modifier.fillMaxWidth(), primary = true) { onSave(note) }
    }
}

// ============================ الخطة ============================
private fun category(pages: Double) = when {
    pages < .5 -> "أقل من نصف وجه"; pages < 1 -> "من نصف وجه لوجه"; pages < 2 -> "من وجه لوجهين"
    pages < 5 -> "من وجهين لخمسة أوجه"; pages < 10 -> "من خمسة لعشرة أوجه"; else -> "أكثر من عشرة أوجه"
}

@Immutable
private data class PlanRow(val index: Int, val s: Surah, val cum: Float, val header: String?)

private val planRows: List<PlanRow> by lazy {
    val total = Quran.surahs.sumOf { it.planPages }
    var cum = 0.0
    val cats = Quran.planOrder.map { category(Quran.surah(it).planPages) }
    Quran.planOrder.mapIndexed { i, n ->
        val s = Quran.surah(n); cum += s.planPages
        PlanRow(i, s, (cum / total).toFloat(), if (i == 0 || cats[i - 1] != cats[i]) "${cats[i]} (${cats.count { it == cats[i] }.ar()} سورة)" else null)
    }
}

@Composable
fun PlanContent(data: UserData, topPad: Dp, onFull: (Int, Boolean) -> Unit, onReview: (Int, Int, Boolean) -> Unit) {
    val p = LocalPalette.current
    val overall = rememberUpdatedState(remember(data.memorized) { data.overall() })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = topPad, bottom = 190.dp)) {
        item(key = "title") {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("خطة الحفظ", style = T.largeTitle, color = p.text)
                Text("من الأقصر للأطول · ١١٤ سورة · بدأت ${fmtDate(data.startDate)}", style = T.subhead, color = p.text2)
                Spacer(Modifier.height(10.dp))
                BarProgress(overall)
            }
        }
        items(planRows, key = { it.s.n }, contentType = { "row" }) { row ->
            Column { PlanItem(row, data, onFull, onReview) }
        }
    }
}

@Composable
private fun PlanItem(row: PlanRow, data: UserData, onFull: (Int, Boolean) -> Unit, onReview: (Int, Int, Boolean) -> Unit) {
            val p = LocalPalette.current
            val s = row.s
            row.header?.let { Text(it, style = T.footnote, color = p.text2, modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 6.dp)) }
            val m = data.memorized[s.n - 1]
            val full = m >= s.ayahs
            ContentCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(if (full) p.primary else p.hairline), contentAlignment = Alignment.Center) {
                        Text((row.index + 1).ar(), style = T.footnote, color = if (full) p.onPrimary else p.text)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("سورة ${s.name}", style = T.headline, color = p.text)
                        val at = data.doneAt[s.n - 1]
                        Text("${m.ar()}/${s.ayahs.ar()} آية · التراكمي ${pct(row.cum)}" + (if (at > 0) " · تم ${fmtDate(at)}" else ""), style = T.caption, color = p.text2)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("حفظ", full) { onFull(s.n, it) }
                    Chip("مراجعة ١", data.review1[s.n - 1]) { onReview(s.n, 1, it) }
                    Chip("مراجعة ٢", data.review2[s.n - 1]) { onReview(s.n, 2, it) }
                }
            }
}

@Composable
private fun Chip(label: String, v: Boolean, on: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).background(if (v) p.primary.copy(alpha = .14f) else p.hairline)
            .clickable { on(!v) }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (v) Icons.Filled.CheckCircle else Icons.Filled.AddCircle, null, tint = if (v) p.primary else p.text3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = T.footnote, color = p.text)
    }
}

// ============================ الإعدادات ============================
@Composable
fun SettingsContent(data: UserData, topPad: Dp, coverage: String, onChange: ((Settings) -> Settings) -> Unit, onStyles: () -> Unit) {
    val p = LocalPalette.current
    val s = data.settings
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item(key = "title") { Text("الإعدادات", style = T.largeTitle, color = p.text, modifier = Modifier.padding(horizontal = 4.dp)) }
        item(key = "wird") {
            Section("الورد اليومي (بالأوجه)") {
                val opts = listOf(1, 2, 4, 8, 12)
                Segmented(listOf("ربع", "نص", "وجه", "وجهين", "٣ أوجه"), opts.indexOf(s.quotaQ).coerceAtLeast(0), Modifier.fillMaxWidth()) { i ->
                    onChange { it.copy(quotaQ = opts[i]) }
                }
                Text("الورد بيمشي على ترتيب الخطة (من الأقصر للأطول)، وتغييره بيعيد حساب ورد النهاردة من مكانك.", style = T.footnote, color = p.text2, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item(key = "look") {
            Section("الشكل") {
                Segmented(listOf("حسب الجهاز", "فاتح", "ليلي"), listOf("system", "light", "dark").indexOf(s.theme).coerceAtLeast(0), Modifier.fillMaxWidth()) { i ->
                    onChange { it.copy(theme = listOf("system", "light", "dark")[i]) }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("شريط التقدم: ${ProgressStyles[s.progressStyle]}", style = T.body, color = p.text, modifier = Modifier.weight(1f))
                    SheetAction(null, "غيّر", onClick = onStyles)
                }
                Spacer(Modifier.height(12.dp))
                Text("حجم خط المصحف", style = T.body, color = p.text)
                Slider(s.fontSize.toFloat(), { v -> onChange { it.copy(fontSize = v.toInt()) } }, valueRange = 18f..40f,
                    colors = SliderDefaults.colors(thumbColor = p.primary, activeTrackColor = p.primary))
                Text(BASMALA, modifier = Modifier.fillMaxWidth(),
                    style = TextStyle(fontFamily = quranFamily(), fontSize = s.fontSize.sp, color = p.ayah, textAlign = TextAlign.Center))
            }
        }
        item(key = "glass") {
            Section("الزجاج والأداء") {
                Segmented(listOf("تلقائي", "كامل", "موفّر"), listOf("auto", "full", "saver").indexOf(s.glass).coerceAtLeast(0), Modifier.fillMaxWidth()) { i ->
                    onChange { it.copy(glass = listOf("auto", "full", "saver")[i]) }
                }
                Text("«تلقائي» بيقفل الـ blur على الأجهزة الضعيفة. «موفّر» = زجاج من غير blur (أخف حاجة).", style = T.footnote, color = p.text2, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                ToggleRow("تقليل الشفافية", s.reduceTransparency) { v -> onChange { it.copy(reduceTransparency = v) } }
                ToggleRow("تقليل الحركة", s.reduceMotion) { v -> onChange { it.copy(reduceMotion = v) } }
            }
        }
        item(key = "tafsir") {
            Section("التفسير الافتراضي") {
                Segmented(listOf("ابن كثير", "الميسر"), if (s.tafsir == "muyassar") 1 else 0, Modifier.fillMaxWidth()) { i ->
                    onChange { it.copy(tafsir = if (i == 0) "ibnkathir" else "muyassar") }
                }
            }
        }
        item(key = "widget") {
            Section("ودجت «آية من آياتي»") {
                Segmented(listOf("من آياتي", "من القرآن كله"), if (s.widgetSource == "fav") 0 else 1, Modifier.fillMaxWidth()) { i ->
                    onChange { it.copy(widgetSource = if (i == 0) "fav" else "all") }
                }
                Text("بتتغير كل ربع ساعة، والضغط عليها بيجيب اللي بعدها.", style = T.footnote, color = p.text2, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item(key = "src") {
            Section("مصادر البيانات") {
                Text("• المصحف: نص الرسم العثماني وترقيم صفحات مصحف المدينة (٦٠٤ صفحة) من alquran.cloud\n• تفسير ابن كثير: spa5k/tafsir_api (وبديله quran.com)\n• التفسير الميسر: alquran.cloud\n• الخط: Amiri Quran\n$coverage",
                    style = T.footnote, color = p.text2)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column {
        Text(title, style = T.footnote, color = p.text2, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
        ContentCard(Modifier.fillMaxWidth(), padding = 16.dp, content = content)
    }
}

@Composable
private fun ToggleRow(label: String, v: Boolean, on: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, color = p.text, modifier = Modifier.weight(1f))
        Switch(v, on, colors = SwitchDefaults.colors(checkedTrackColor = p.primary, checkedThumbColor = p.onPrimary))
    }
}
