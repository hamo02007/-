package com.m7mdov.hifzi.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * ألوان هادية إسلامية مريحة للعين: ورق المصحف الكريمي + أخضر زيتوني غامق + ذهبي باهت.
 * الوضع الليلي مش أسود صافي: سطح أساسي غامق + سطح مرفوع أفتح (base / elevated) زي ما أبل بتقول.
 */
@Immutable
data class Palette(
    val isDark: Boolean,
    val bg: Color, val bgDeep: Color,
    val surface: Color, val surfaceAlt: Color,
    val text: Color, val text2: Color, val text3: Color,
    val primary: Color, val onPrimary: Color,
    val gold: Color, val hairline: Color,
    val wird: Color, val fav: Color,
    val glassTint: Color, val glassSolid: Color,
    val ayah: Color, val danger: Color
)

val LightPalette = Palette(
    isDark = false,
    bg = Color(0xFFF3EEE2), bgDeep = Color(0xFFE8E0CD),
    surface = Color(0xFFFCFAF4), surfaceAlt = Color(0xFFF5F0E4),
    text = Color(0xFF1D2A25), text2 = Color(0xFF4E5C56), text3 = Color(0xFF6D7A74),
    primary = Color(0xFF1E5E4E), onPrimary = Color.White,
    gold = Color(0xFF8E6E3B), hairline = Color(0x1F1D2A25),
    wird = Color(0x40C9A66B), fav = Color(0x2E1E5E4E),
    glassTint = Color(0x99FCFAF4), glassSolid = Color(0xF2FAF7EF),
    ayah = Color(0xFF17201C), danger = Color(0xFFB3261E)
)

val DarkPalette = Palette(
    isDark = true,
    bg = Color(0xFF0F1714), bgDeep = Color(0xFF0B120F),
    surface = Color(0xFF18231F), surfaceAlt = Color(0xFF1E2B26),
    text = Color(0xFFEAE3D2), text2 = Color(0xFFBDC1B6), text3 = Color(0xFF9AA197),
    primary = Color(0xFF86C7AC), onPrimary = Color(0xFF0F1714),
    gold = Color(0xFFD6B47E), hairline = Color(0x26EAE3D2),
    wird = Color(0x3DD6B47E), fav = Color(0x3386C7AC),
    glassTint = Color(0x8C18231F), glassSolid = Color(0xF21A2521),
    ayah = Color(0xFFEFE8D6), danger = Color(0xFFF2B8B5)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** سلّم الخطوط بتاع أبل (iOS Large) — الأوزان من Regular وطالع بس */
object T {
    val largeTitle = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
    val title2 = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    val title3 = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
    val headline = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 24.sp)
    val callout = TextStyle(fontSize = 16.sp, lineHeight = 21.sp)
    val subhead = TextStyle(fontSize = 15.sp, lineHeight = 20.sp)
    val footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    val caption2 = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun HifziTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) darkColorScheme(primary = p.primary, onPrimary = p.onPrimary, background = p.bg, surface = p.surface, onSurface = p.text, onBackground = p.text)
    else lightColorScheme(primary = p.primary, onPrimary = p.onPrimary, background = p.bg, surface = p.surface, onSurface = p.text, onBackground = p.text)
    CompositionLocalProvider(LocalPalette provides p) { MaterialTheme(colorScheme = scheme, content = content) }
}
