package com.m7mdov.hifzi.data

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class Surah(val n: Int, val name: String, val ayahs: Int, val planIndex: Int, val planPages: Double)

@Immutable
data class AyahRef(val surah: Int, val ayah: Int) {
    fun key() = "$surah:$ayah"
    companion object {
        fun parse(k: String): AyahRef? {
            val i = k.indexOf(':'); if (i <= 0) return null
            val s = k.substring(0, i).toIntOrNull() ?: return null
            val a = k.substring(i + 1).toIntOrNull() ?: return null
            return if (s in 1..114) AyahRef(s, a) else null
        }
    }
}

/** جزء من سورة على صفحة واحدة */
@Immutable
data class PageSegment(val surah: Int, val fromAyah: Int, val toAyah: Int)

/**
 * بيانات المصحف كلها أوفلاين من assets:
 * نص عثماني (سطر لكل آية) + بداية كل صفحة من صفحات مصحف المدينة (٦٠٤) + الجزء.
 * بتتحمّل مرة واحدة في الخلفية.
 */
object Quran {
    const val PAGES = 604
    lateinit var surahs: List<Surah>; private set
    lateinit var planOrder: List<Int>; private set
    private lateinit var surahOffset: IntArray      // أول آية في كل سورة (فهرس عام من ٠)
    private lateinit var lines: Array<String>
    private lateinit var pageStart: IntArray        // ٦٠٥ عنصر
    private lateinit var pageJuz: IntArray
    private lateinit var pageOf: IntArray           // صفحة كل آية
    private lateinit var weight: FloatArray         // وزن الآية من صفحتها (مجموع الصفحة = ١)
    private lateinit var surahStartPage: IntArray
    @Volatile var loaded = false; private set
    @Volatile private var font: Typeface? = null
    private val tafsirCache = android.util.LruCache<String, List<String>>(8)

    @Synchronized
    fun load(ctx: Context) {
        if (loaded) return
        val js = JSONObject(ctx.assets.open("meta/surahs.json").bufferedReader().use { it.readText() })
        val arr = js.getJSONArray("surahs")
        surahs = List(arr.length()) {
            val o = arr.getJSONObject(it)
            Surah(o.getInt("n"), o.getString("name"), o.getInt("ayahs"), o.getInt("plan"), o.getDouble("pages"))
        }
        val ord = js.getJSONArray("order"); planOrder = List(ord.length()) { ord.getInt(it) }
        surahOffset = IntArray(115); for (i in 0 until 114) surahOffset[i + 1] = surahOffset[i] + surahs[i].ayahs

        val l = try { ctx.assets.open("quran/quran.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() } } catch (e: Exception) { emptyList() }
        lines = Array(6236) { l.getOrElse(it) { "" } }

        val pj = try { JSONObject(ctx.assets.open("quran/pages.json").bufferedReader().use { it.readText() }) } catch (e: Exception) { null }
        pageStart = IntArray(PAGES + 1); pageJuz = IntArray(PAGES)
        if (pj != null) {
            val s = pj.getJSONArray("start"); val j = pj.getJSONArray("juz")
            for (i in 0 until PAGES) { pageStart[i] = s.getInt(i); pageJuz[i] = j.getInt(i) }
        } else for (i in 0 until PAGES) { pageStart[i] = i * 6236 / PAGES; pageJuz[i] = i / 20 + 1 }
        pageStart[PAGES] = 6236
        pageOf = IntArray(6236)
        weight = FloatArray(6236)
        for (p in 0 until PAGES) {
            var total = 0
            for (g in pageStart[p] until pageStart[p + 1]) { pageOf[g] = p + 1; total += lines[g].length.coerceAtLeast(1) }
            for (g in pageStart[p] until pageStart[p + 1]) weight[g] = lines[g].length.coerceAtLeast(1).toFloat() / total.coerceAtLeast(1)
        }
        surahStartPage = IntArray(115) { if (it == 0) 1 else pageOf[surahOffset[it - 1]] }
        loaded = true
    }

    val hasText get() = loaded && lines[0].isNotEmpty()
    fun surah(n: Int) = surahs[n - 1]
    fun global(r: AyahRef) = surahOffset[r.surah - 1] + r.ayah - 1
    fun refOf(g: Int): AyahRef { var s = 1; while (s < 114 && surahOffset[s] <= g) s++; return AyahRef(s, g - surahOffset[s - 1] + 1) }
    fun text(r: AyahRef): String = if (!loaded) "" else lines.getOrElse(global(r)) { "" }
    fun pageOf(r: AyahRef) = pageOf[global(r)]
    fun weight(r: AyahRef) = weight[global(r)]
    fun juzOfPage(p: Int) = pageJuz[(p - 1).coerceIn(0, PAGES - 1)]
    fun surahStartPage(s: Int) = surahStartPage[s]

    /** أجزاء السور اللي على الصفحة بالترتيب */
    fun segments(page: Int): List<PageSegment> {
        val out = ArrayList<PageSegment>(3)
        var g = pageStart[page - 1]; val end = pageStart[page]
        while (g < end) {
            val r = refOf(g)
            val lastInSurah = surahOffset[r.surah] - 1
            val segEnd = minOf(end - 1, lastInSurah)
            out += PageSegment(r.surah, r.ayah, r.ayah + (segEnd - g))
            g = segEnd + 1
        }
        return out
    }

    fun firstSurahOnPage(page: Int) = refOf(pageStart[page - 1]).surah

    fun tafsir(ctx: Context, source: String, r: AyahRef): String {
        val key = "$source/${r.surah}"
        val list = tafsirCache.get(key) ?: run {
            val l = try {
                val a = JSONArray(ctx.assets.open("tafsir/$source/${r.surah}.json").bufferedReader().use { it.readText() })
                List(a.length()) { a.optString(it) }
            } catch (e: Exception) { emptyList() }
            tafsirCache.put(key, l); l
        }
        var t = list.getOrNull(r.ayah - 1).orEmpty()
        if (t.isBlank() && source == "ibnkathir") {
            var i = r.ayah - 2
            while (i >= 0 && t.isBlank()) { t = list.getOrNull(i).orEmpty(); i-- }
            if (t.isNotBlank()) t = "(تفسير مشترك مع الآيات اللي قبلها)\n\n$t"
        }
        return t
    }

    fun quranFont(ctx: Context): Typeface {
        font?.let { return it }
        val f = try { Typeface.createFromAsset(ctx.assets, "fonts/quran.ttf") } catch (e: Exception) { Typeface.SERIF }
        font = f; return f
    }

    fun randomAyah(seed: Long): AyahRef = refOf(java.util.Random(seed).nextInt(6236))
}

private val AR = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
fun Int.ar(): String { val s = toString(); val b = StringBuilder(s.length); for (c in s) b.append(if (c in '0'..'9') AR[c - '0'] else c); return b.toString() }
fun String.arDigits(): String { val b = StringBuilder(length); for (c in this) b.append(if (c in '0'..'9') AR[c - '0'] else c); return b.toString() }
