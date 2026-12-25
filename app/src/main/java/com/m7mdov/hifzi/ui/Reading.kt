package com.m7mdov.hifzi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m7mdov.hifzi.data.*

// ============================ المصحف ============================

@Composable
fun ReaderContent(pager: PagerState, data: UserData, topPad: Dp, onAyahTap: (AyahRef) -> Unit) {
    HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { it }) { i ->
        MushafPage(
            page = i + 1, favKeys = data.favKeys, fontSize = data.settings.fontSize, mode = PageMode(),
            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = topPad, bottom = 96.dp),
            onAyahTap = onAyahTap
        )
    }
}

@Composable
fun ReaderChrome(
    page: Int,
    modifier: Modifier = Modifier,
    onIndex: () -> Unit,
    onGoTo: () -> Unit,
    onAddFav: () -> Unit
) {
    val p = LocalPalette.current
    var fab by remember { mutableStateOf(false) }
    Box(modifier.fillMaxSize()) {
        GlassSurface(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp).heightIn(min = 48.dp).clickable(onClick = onIndex),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("سورة ${Quran.surah(Quran.firstSurahOnPage(page)).name}", style = T.headline, color = p.text)
                Text("الجزء ${Quran.juzOfPage(page).ar()} · صفحة ${page.ar()}", style = T.caption, color = p.text2)
            }
        }
        FabCluster(
            open = fab,
            actions = listOf(
                Triple(Icons.Filled.List, "فهرس السور") { fab = false; onIndex() },
                Triple(Icons.Filled.Search, "روح لصفحة") { fab = false; onGoTo() },
                Triple(Icons.Filled.FavoriteBorder, "آية أثّرت فيّا") { fab = false; onAddFav() }
            ),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 18.dp, bottom = 104.dp),
            toggleIcon = Icons.Filled.Add
        ) { fab = !fab }
    }
}

// ============================ ورد النهاردة ============================

@Composable
fun WirdContent(pager: PagerState, pages: List<Int>, data: UserData, hide: Boolean, topPad: Dp, onAyahTap: (AyahRef) -> Unit) {
    val p = LocalPalette.current
    if (pages.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("ما شاء الله — ختمت الخطة كلها. ربنا يثبّته في قلبك.", style = T.title3, color = p.primary, textAlign = TextAlign.Center)
        }
        return
    }
    val targets = remember(data.wird) { data.wird.toSet() }
    val mode = remember(targets, hide) { PageMode(targets, hide) }
    HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { pages.getOrElse(it) { it } }) { i ->
        val page = pages.getOrElse(i) { pages.last() }
        MushafPage(
            page = page, favKeys = data.favKeys, fontSize = data.settings.fontSize, mode = mode,
            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = topPad, bottom = 168.dp),
            onAyahTap = onAyahTap
        )
    }
}

@Composable
fun WirdChrome(
    pages: List<Int>,
    current: Int,
    data: UserData,
    hide: Boolean,
    modifier: Modifier = Modifier,
    onToggleHide: () -> Unit,
    onMarkPage: (List<AyahRef>) -> Unit,
    onAdvance: () -> Unit
) {
    val p = LocalPalette.current
    val page = pages.getOrNull(current)
    val pageTargets = remember(data.wird, page) { if (page == null) emptyList() else data.wird.filter { Quran.pageOf(it) == page } }
    val pageDone = pageTargets.isNotEmpty() && pageTargets.all { data.isMemorized(it) }
    val done = data.wirdDone(); val total = data.wird.size
    Box(modifier.fillMaxSize()) {
        GlassSurface(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (page == null) "ورد النهاردة" else "ورد النهاردة · صفحة ${(current + 1).ar()} من ${pages.size.ar()}",
                    style = T.headline, color = p.text
                )
                Text("${quotaLabel(data.settings.quotaQ)} · حفظت ${done.ar()} من ${total.ar()} آية", style = T.caption, color = p.text2)
            }
        }
        if (page != null) {
            // شريط الأكشنز: عنصر واحد بس ملوّن (الأكشن الأساسي)
            Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 92.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassIconButton(if (hide) Icons.Filled.Lock else Icons.Filled.Face, if (hide) "إظهار الآيات" else "اختبر نفسك (إخفاء)", size = 52.dp, onClick = onToggleHide)
                GlassButton("أسبق", icon = Icons.Filled.Add, prominent = pageDone && done >= total, onClick = onAdvance)
                GlassButton(
                    if (pageDone) "الصفحة محفوظة" else "حفظت الصفحة دي",
                    icon = Icons.Filled.CheckCircle, prominent = !pageDone,
                    modifier = Modifier.weight(1f, fill = false)
                ) { if (!pageDone) onMarkPage(pageTargets) }
            }
        }
    }
}
