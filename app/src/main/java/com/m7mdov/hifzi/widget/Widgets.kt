package com.m7mdov.hifzi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.work.*
import com.m7mdov.hifzi.MainActivity
import com.m7mdov.hifzi.R
import com.m7mdov.hifzi.data.*
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * الودجتس الأربعة. الويدجت مش بتدعم blur حقيقي، فالزجاج هنا "مُحاكى":
 * طبقة شفافة + حافة ضوء + لمعة علوية (drawable/widget_glass) — ونص المصحف بيترسم Bitmap بالخط العثماني.
 * كل التحديث في خيط خلفي (goAsync) عشان ما يعطّلش الهوم سكرين على الأجهزة الضعيفة.
 */
object Widgets {
    const val ACTION_NEXT = "com.m7mdov.hifzi.NEXT_AYAH"
    private const val ROTATE = 15 * 60 * 1000L

    fun updateAll(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        listOf(AyahWidget::class.java, OverallWidget::class.java, TodayWidget::class.java, DailyWidget::class.java).forEach { c ->
            val ids = m.getAppWidgetIds(ComponentName(ctx, c))
            if (ids.isNotEmpty()) ctx.sendBroadcast(Intent(ctx, c).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }

    private fun dark(ctx: Context) = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private fun ink(ctx: Context) = if (dark(ctx)) 0xFFEFE8D6.toInt() else 0xFF17201C.toInt()
    private fun accent(ctx: Context) = if (dark(ctx)) 0xFF86C7AC.toInt() else 0xFF1E5E4E.toInt()
    private fun gold(ctx: Context) = if (dark(ctx)) 0xFFD6B47E.toInt() else 0xFF8E6E3B.toInt()
    private fun dp(ctx: Context, v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics)

    private fun sizePx(ctx: Context, m: AppWidgetManager, id: Int, defW: Int, defH: Int): Pair<Int, Int> {
        val o = m.getAppWidgetOptions(id)
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defW).takeIf { it > 0 } ?: defW
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, defH).takeIf { it > 0 } ?: defH
        // سقف للحجم عشان الذاكرة على الأجهزة الضعيفة
        return dp(ctx, w.toFloat()).toInt().coerceIn(200, 1000) to dp(ctx, h.toFloat()).toInt().coerceIn(120, 1000)
    }

    /** نص عثماني مشكّل → Bitmap، بيصغّر الخط لحد ما يدخل في المساحة */
    private fun ayahBitmap(ctx: Context, text: String, w0: Int, h0: Int): Bitmap {
        // حد أقصى ١٥٠ ألف بكسل (~٦٠٠ كيلو) عشان حدود الـ Binder وذاكرة الأجهزة الضعيفة؛ الـ ImageView بيكبّرها
        val k = kotlin.math.min(1f, kotlin.math.sqrt(150_000f / (w0.toFloat() * h0)))
        val w = (w0 * k).toInt().coerceAtLeast(100); val h = (h0 * k).toInt().coerceAtLeast(50)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Quran.quranFont(ctx); color = ink(ctx) }
        var size = dp(ctx, 26f) * k
        var layout: StaticLayout
        do {
            tp.textSize = size
            layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, w)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1.25f).setIncludePad(true).build()
            size *= .9f
        } while (layout.height > h && size > dp(ctx, 11f) * k)
        val lh = layout.height.coerceAtMost(h).coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, lh, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.save(); c.clipRect(0, 0, w, lh); layout.draw(c); c.restore()
        return bmp
    }

    private fun ringBitmap(ctx: Context, f: Float, sizePx: Int): Bitmap {
        val b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val sw = sizePx * .1f
        val r = RectF(sw, sw, sizePx - sw, sizePx - sw)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
        p.color = (accent(ctx) and 0x00FFFFFF) or 0x2E000000
        c.drawArc(r, 0f, 360f, false, p)
        p.color = accent(ctx)
        if (f > 0f) c.drawArc(r, -90f, 360f * f.coerceIn(0.005f, 1f), false, p)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink(ctx); textSize = sizePx * .22f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        val t = "${(f * 100).toInt().ar()}٪"
        c.drawText(t, sizePx / 2f, sizePx / 2f - (tp.descent() + tp.ascent()) / 2, tp)
        return b
    }

    private fun openApp(ctx: Context, tab: Int, req: Int): PendingIntent =
        PendingIntent.getActivity(ctx, req, Intent(ctx, MainActivity::class.java).putExtra("tab", tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    // ١) آية من آياتي / من القرآن كله — بتتغير كل ربع ساعة
    fun ayah(ctx: Context, m: AppWidgetManager, id: Int) {
        val d = Hifz.state.value
        val bucket = System.currentTimeMillis() / ROTATE + Hifz.widgetTick
        val favs = d.favorites
        val ref = if (d.settings.widgetSource == "fav" && favs.isNotEmpty()) favs[(bucket % favs.size).toInt()].ref
                  else Quran.randomAyah(bucket * 7919 + 13)
        val (w, h) = sizePx(ctx, m, id, 250, 180)
        val v = RemoteViews(ctx.packageName, R.layout.widget_ayah)
        val pad = dp(ctx, 32f).toInt()
        v.setImageViewBitmap(R.id.w_ayah, ayahBitmap(ctx, Quran.text(ref) + " \uFD3F${ref.ayah.ar()}\uFD3E", (w - pad).coerceAtLeast(160), (h - dp(ctx, 56f).toInt()).coerceAtLeast(80)))
        v.setTextViewText(R.id.w_title, if (d.settings.widgetSource == "fav" && favs.isNotEmpty()) "من آياتي" else "آية من القرآن")
        v.setTextViewText(R.id.w_ref, "سورة ${Quran.surah(ref.surah).name} · ${ref.ayah.ar()}")
        v.setTextColor(R.id.w_title, gold(ctx))
        val next = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, AyahWidget::class.java).setAction(ACTION_NEXT), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        v.setOnClickPendingIntent(R.id.w_root, next)
        m.updateAppWidget(id, v)
    }

    // ٢) التقدّم الكلي
    fun overall(ctx: Context, m: AppWidgetManager, id: Int) {
        val d = Hifz.state.value
        val v = RemoteViews(ctx.packageName, R.layout.widget_progress)
        v.setImageViewBitmap(R.id.w_ring, ringBitmap(ctx, d.overall(), dp(ctx, 76f).toInt()))
        v.setTextViewText(R.id.w_title, "تقدّمك في الحفظ")
        v.setTextViewText(R.id.w_value, "${d.totalAyahs().ar()} آية")
        v.setTextViewText(R.id.w_sub, "${d.completedSurahs().ar()} سورة من ١١٤ · ${d.streak.ar()} يوم متتالي")
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx, 4, 2))
        m.updateAppWidget(id, v)
    }

    // ٣) تقدّم النهاردة
    fun today(ctx: Context, m: AppWidgetManager, id: Int) {
        Hifz.refreshDay()
        val d = Hifz.state.value
        val f = if (d.wirdBase == 0) 1f else d.wirdBaseDone().toFloat() / d.wirdBase
        val v = RemoteViews(ctx.packageName, R.layout.widget_progress)
        v.setImageViewBitmap(R.id.w_ring, ringBitmap(ctx, f, dp(ctx, 76f).toInt()))
        v.setTextViewText(R.id.w_title, "ورد النهاردة")
        v.setTextViewText(R.id.w_value, d.wird.firstOrNull()?.let { "سورة ${Quran.surah(it.surah).name}" } ?: "ختمت الخطة")
        v.setTextViewText(R.id.w_sub, com.m7mdov.hifzi.ui.statusLine(d))
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx, 2, 3))
        m.updateAppWidget(id, v)
    }

    // ٤) آية اليوم: عشوائية ثابتة طول اليوم + اسم السورة ورقمها
    fun daily(ctx: Context, m: AppWidgetManager, id: Int) {
        val ref = Quran.randomAyah(Hifz.todayStr().hashCode().toLong() * 31 + 7)
        val (w, h) = sizePx(ctx, m, id, 250, 180)
        val v = RemoteViews(ctx.packageName, R.layout.widget_ayah)
        v.setTextViewText(R.id.w_title, "آية اليوم")
        v.setTextColor(R.id.w_title, gold(ctx))
        v.setImageViewBitmap(R.id.w_ayah, ayahBitmap(ctx, Quran.text(ref) + " \uFD3F${ref.ayah.ar()}\uFD3E", (w - dp(ctx, 32f).toInt()).coerceAtLeast(160), (h - dp(ctx, 56f).toInt()).coerceAtLeast(80)))
        v.setTextViewText(R.id.w_ref, "سورة ${Quran.surah(ref.surah).name} · رقمها ${ref.surah.ar()} · الآية ${ref.ayah.ar()}")
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx, 0, 4))
        m.updateAppWidget(id, v)
    }

    fun scheduleRotation(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            "ayah_rotate", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RotateWorker>(15, TimeUnit.MINUTES).build()
        )
    }
    fun cancelRotation(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork("ayah_rotate")
}

class RotateWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        Hifz.ensureInit(applicationContext)
        val m = AppWidgetManager.getInstance(applicationContext)
        m.getAppWidgetIds(ComponentName(applicationContext, AyahWidget::class.java)).forEach { Widgets.ayah(applicationContext, m, it) }
        return Result.success()
    }
}

/** أساس مشترك: كل الشغل في خيط خلفي مع goAsync */
abstract class BaseWidget(private val draw: (Context, AppWidgetManager, Int) -> Unit) : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) = bg(ctx) { ids.forEach { draw(ctx, m, it) } }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: android.os.Bundle) = bg(ctx) { draw(ctx, m, id) }
    protected fun bg(ctx: Context, block: () -> Unit) {
        val pr = goAsync()
        val app = ctx.applicationContext
        thread(name = "widget") {
            try { Hifz.ensureInit(app); block() } catch (_: Throwable) {} finally { pr.finish() }
        }
    }
}

class AyahWidget : BaseWidget(Widgets::ayah) {
    override fun onEnabled(ctx: Context) = Widgets.scheduleRotation(ctx)
    override fun onDisabled(ctx: Context) { Widgets.cancelRotation(ctx) }
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action == Widgets.ACTION_NEXT) {
            val m = AppWidgetManager.getInstance(ctx)
            bg(ctx) { Hifz.widgetTick = Hifz.widgetTick + 1; m.getAppWidgetIds(ComponentName(ctx, AyahWidget::class.java)).forEach { Widgets.ayah(ctx, m, it) } }
        } else super.onReceive(ctx, i)
    }
}
class OverallWidget : BaseWidget(Widgets::overall)
class TodayWidget : BaseWidget(Widgets::today)
class DailyWidget : BaseWidget(Widgets::daily)
