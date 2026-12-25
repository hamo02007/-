package com.m7mdov.hifzi

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m7mdov.hifzi.data.*
import com.m7mdov.hifzi.ui.*
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private val startTab = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        startTab.intValue = intent?.getIntExtra("tab", 0) ?: 0
        val crash = getSharedPreferences("crash", Context.MODE_PRIVATE).let { sp ->
            sp.getString("last", null).also { if (it != null) sp.edit().remove("last").apply() }
        }
        setContent {
            val data by vm.state.collectAsStateWithLifecycle()
            HifziTheme(data.settings.theme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (!data.ready) Splash() else App(data, vm::onEvent, startTab)
                    var c by remember { mutableStateOf(crash) }
                    c?.let { CrashDialog(it) { c = null } }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        startTab.intValue = intent.getIntExtra("tab", startTab.intValue)
    }

    override fun onResume() { super.onResume(); Hifz.refreshDay() }
}

@Composable
private fun Splash() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().background(p.bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("حِفظي", style = T.largeTitle, color = p.primary)
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = p.primary, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
    }
}

/** الجهاز ضعيف؟ (رام قليلة أو أندرويد قبل ١٢ اللي مفيهوش blur بالـ RenderEffect) */
private fun weakDevice(ctx: Context): Boolean {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    return am.isLowRamDevice || Build.VERSION.SDK_INT < 31 || mi.totalMem < 3L * 1024 * 1024 * 1024 ||
        Runtime.getRuntime().availableProcessors() < 6
}

private sealed interface Sheet {
    data class Tafsir(val ref: AyahRef) : Sheet
    data class Actions(val ref: AyahRef) : Sheet
    data class Note(val fav: Favorite) : Sheet
    data object Surahs : Sheet
    data object GoTo : Sheet
    data object AddFav : Sheet
    data object Style : Sheet
}

private val Tabs = listOf(
    TabItem("الرئيسية", Icons.Filled.Home),
    TabItem("المصحف", Icons.Filled.Menu),
    TabItem("ورد النهاردة", Icons.Filled.PlayArrow),
    TabItem("آياتي", Icons.Filled.Favorite),
    TabItem("الخطة", Icons.Filled.DateRange)
)
private const val SETTINGS = 5

@Composable
fun App(data: UserData, on: (AppEvent) -> Unit, startTab: MutableIntState) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val s = data.settings
    val weak = remember { weakDevice(ctx) }
    val glass = remember(s.glass, s.reduceTransparency, s.reduceMotion, weak) {
        GlassConfig(
            blur = when (s.glass) { "full" -> true; "saver" -> false; else -> !weak },
            rich = !weak, opaque = s.reduceTransparency, motion = !s.reduceMotion
        )
    }
    val haze = rememberHazeState()
    val tab = startTab
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var hide by remember { mutableStateOf(false) }

    val reader = rememberPagerState(initialPage = (Hifz.lastPage() - 1).coerceIn(0, Quran.PAGES - 1)) { Quran.PAGES }
    val wirdPages = remember(data.wird) { data.wirdPages() }
    val wirdPagesState = rememberUpdatedState(wirdPages)
    val wird = rememberPagerState { wirdPagesState.value.size }

    LaunchedEffect(reader) {
        snapshotFlow { reader.settledPage }.distinctUntilChanged().collect { Hifz.saveLastPage(it + 1) }
    }
    BackHandler(enabled = tab.intValue != 0 || sheet != null) { if (sheet != null) sheet = null else tab.intValue = 0 }

    val topPad = with(androidx.compose.ui.platform.LocalDensity.current) {
        WindowInsets.statusBars.getTop(this).toDp()
    } + 76.dp
    val scope = rememberCoroutineScope()
    fun openPage(page: Int) {
        tab.intValue = 1
        scope.launch { reader.scrollToPage((page - 1).coerceIn(0, Quran.PAGES - 1)) }
    }
    val onAyahTap: (AyahRef) -> Unit = { sheet = Sheet.Actions(it) }

    CompositionLocalProvider(LocalGlass provides glass, LocalHaze provides haze) {
        Box(Modifier.fillMaxSize().background(p.bg)) {
            // طبقة المحتوى (مصدر الـ blur) — معتمة
            Box(Modifier.fillMaxSize().hazeSource(haze)) {
                when (tab.intValue) {
                    0 -> HomeContent(data, topPad, onOpenWird = { tab.intValue = 2 }, onTafsir = { sheet = Sheet.Tafsir(it) }, onChangeStyle = { sheet = Sheet.Style })
                    1 -> ReaderContent(reader, data, topPad, onAyahTap)
                    2 -> WirdContent(wird, wirdPages, data, hide, topPad, onAyahTap)
                    3 -> FavoritesContent(data, topPad, onTafsir = { sheet = Sheet.Tafsir(it) }, onEdit = { sheet = Sheet.Note(it) }, onRemove = { on(AppEvent.RemoveFav(it)) })
                    4 -> PlanContent(data, topPad, onFull = { n, v -> on(AppEvent.SurahFull(n, v)) }, onReview = { n, w, v -> on(AppEvent.Review(n, w, v)) })
                    else -> SettingsContent(data, topPad, coverage = rememberCoverage(), onChange = { on(AppEvent.ChangeSettings(it)) }, onStyles = { sheet = Sheet.Style })
                }
                if (!Quran.hasText) MissingData()
            }
            EdgeFade(top = true, height = topPad, modifier = Modifier.align(Alignment.TopCenter))

            // الطبقة العائمة (زجاج)
            when (tab.intValue) {
                1 -> ReaderChrome(reader.currentPage + 1, onIndex = { sheet = Sheet.Surahs }, onGoTo = { sheet = Sheet.GoTo }, onAddFav = { sheet = Sheet.AddFav })
                2 -> WirdChrome(wirdPages, wird.currentPage, data, hide, onToggleHide = { hide = !hide },
                    onMarkPage = { on(AppEvent.Memorize(it)) },
                    onAdvance = {
                        on(AppEvent.Advance)
                        scope.launch { kotlinx.coroutines.delay(60); wird.animateScrollToPage((wirdPagesState.value.size - 1).coerceAtLeast(0)) }
                    })
                0, 3, 4, SETTINGS -> TopBar(tab.intValue, onSettings = { tab.intValue = if (tab.intValue == SETTINGS) 0 else SETTINGS }, onAdd = { sheet = Sheet.AddFav })
            }
            GlassTabBar(
                Tabs, selected = tab.intValue.coerceAtMost(4).let { if (tab.intValue == SETTINGS) 0 else it }, minimized = tab.intValue == 1,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)
            ) { tab.intValue = it }
        }

        when (val sh = sheet) {
            is Sheet.Tafsir -> TafsirSheet(sh.ref, s.tafsir, sh.ref in data.favKeys, { on(AppEvent.ToggleFav(sh.ref)) }) { sheet = null }
            is Sheet.Actions -> AyahActionsSheet(
                sh.ref, sh.ref in data.favKeys, data.isMemorized(sh.ref),
                onToggleFav = { on(AppEvent.ToggleFav(sh.ref)) },
                onTafsir = { sheet = Sheet.Tafsir(sh.ref) },
                onMemorize = { on(AppEvent.Memorize(listOf(sh.ref))); sheet = null },
                onUnmark = { on(AppEvent.UnmarkFrom(sh.ref)); sheet = null },
                onDismiss = { sheet = null }
            )
            is Sheet.Note -> NoteSheet(sh.fav, { on(AppEvent.UpdateNote(sh.fav.ref, it)); sheet = null }) { sheet = null }
            Sheet.Surahs -> SurahPickerSheet({ sheet = null }) { sheet = null; openPage(Quran.surahStartPage(it.n)) }
            Sheet.GoTo -> GoToPageSheet(reader.currentPage + 1, { sheet = null }) { sheet = null; openPage(it) }
            Sheet.AddFav -> AddFavoriteSheet(
                presetSurahs = if (tab.intValue == 1) Quran.segments(reader.currentPage + 1).map { it.surah } else emptyList(),
                onSave = { r, n -> on(AppEvent.AddFav(r, n)); sheet = null }
            ) { sheet = null }
            Sheet.Style -> StylePickerSheet(data, { i -> on(AppEvent.ChangeSettings { it.copy(progressStyle = i) }) }) { sheet = null }
            null -> {}
        }
    }
}

/** شريط علوي زجاجي للصفحات العادية: زرار الإعدادات + زرار إضافة آية في «آياتي» */
@Composable
private fun TopBar(tab: Int, onSettings: () -> Unit, onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GlassIconButton(if (tab == SETTINGS) Icons.Filled.Close else Icons.Filled.Settings, if (tab == SETTINGS) "رجوع" else "الإعدادات", size = 48.dp, onClick = onSettings)
            if (tab == 3) GlassIconButton(Icons.Filled.Add, "سجّل آية", size = 48.dp, prominent = true, onClick = onAdd)
        }
    }
}

@Composable
private fun MissingData() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().background(p.bg).padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            "نص المصحف مش موجود جوه التطبيق. ده معناه إن خطوة «تحميل المصحف والتفسير» في جت هب فشلت وقت البناء. افتح تبويب Actions وشوف الخطوة دي.",
            style = T.callout, color = p.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun rememberCoverage(): String {
    val ctx = LocalContext.current
    return remember {
        try {
            val o = JSONObject(ctx.assets.open("meta/tafsir_coverage.json").bufferedReader().use { it.readText() })
            "• تغطية التفسير: ابن كثير ${o.optInt("ibnkathir").ar()} آية · الميسر ${o.optInt("muyassar").ar()} آية من ٦٢٣٦"
        } catch (e: Exception) { "• تقرير تغطية التفسير مش موجود" }
    }
}
