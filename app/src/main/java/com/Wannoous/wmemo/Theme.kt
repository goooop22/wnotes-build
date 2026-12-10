package com.Wannoous.wmemo

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

class WPal(
    val blue: Color,
    val blueSoft: Color,
    val bg: Color,
    val card: Color,
    val card2: Color,
    val ink: Color,
    val ink2: Color,
    val grey: Color,
    val grey2: Color,
    val line: Color,
    val line2: Color,
    val redInk: Color,
    val redBg: Color,
    val redSolid: Color,
    val green: Color,
    val amber: Color,
    val purple: Color,
    val warnBg: Color,
    val warnInk: Color,
    val warnIcon: Color,
    val chipInk: Color,
    val trackOff: Color,
    val hl: Color,
    val hlActive: Color
)

val LightPal = WPal(
    blue = Color(0xFF2F5BE0),
    blueSoft = Color(0xFFE8EDFD),
    bg = Color(0xFFF4F6FB),
    card = Color(0xFFFFFFFF),
    card2 = Color(0xFFF2F4F8),
    ink = Color(0xFF0F1420),
    ink2 = Color(0xFF2B3446),
    grey = Color(0xFF6B7488),
    grey2 = Color(0xFF8A93A6),
    line = Color(0xFFE7EAF2),
    line2 = Color(0xFFC9D0DE),
    redInk = Color(0xFFB3261E),
    redBg = Color(0xFFFFF5F5),
    redSolid = Color(0xFFD92D2D),
    green = Color(0xFF12A150),
    amber = Color(0xFFE0A11B),
    purple = Color(0xFF7C5CE0),
    warnBg = Color(0xFFFFF7E6),
    warnInk = Color(0xFF6B5200),
    warnIcon = Color(0xFFB07A00),
    chipInk = Color(0xFF5F6878),
    trackOff = Color(0xFFFFFFFF),
    hl = Color(0xFFFFEDB0),
    hlActive = Color(0xFFFFD666)
)

val DarkPal = WPal(
    blue = Color(0xFF5A82FF),
    blueSoft = Color(0xFF1B2440),
    bg = Color(0xFF0D1117),
    card = Color(0xFF161B23),
    card2 = Color(0xFF1E242E),
    ink = Color(0xFFEDF1F8),
    ink2 = Color(0xFFC6CEDB),
    grey = Color(0xFF9BA5B6),
    grey2 = Color(0xFF818B9D),
    line = Color(0xFF232A35),
    line2 = Color(0xFF3A4250),
    redInk = Color(0xFFFF8A80),
    redBg = Color(0xFF2A1719),
    redSolid = Color(0xFFB03131),
    green = Color(0xFF4FD08A),
    amber = Color(0xFFF0B840),
    purple = Color(0xFFA78BFF),
    warnBg = Color(0xFF2C2312),
    warnInk = Color(0xFFF2CE86),
    warnIcon = Color(0xFFE5B45C),
    chipInk = Color(0xFFAEB7C6),
    trackOff = Color(0xFF2A3240),
    hl = Color(0xFF4A3C10),
    hlActive = Color(0xFF6B5410)
)

val LocalWPal = staticCompositionLocalOf { LightPal }
val LocalDark = staticCompositionLocalOf { false }

val Blue: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.blue

val BlueSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.blueSoft

val Bg: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.bg

val Card: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.card

val Card2: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.card2

val Ink: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.ink

val Ink2: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.ink2

val Grey: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.grey

val Grey2: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.grey2

val Line: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.line

val Line2: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.line2

val RedInk: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.redInk

val RedBg: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.redBg

val RedSolid: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.redSolid

val Green: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.green

val Amber: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.amber

val Purple: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.purple

val WarnBg: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.warnBg

val WarnInk: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.warnInk

val WarnIcon: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.warnIcon

val ChipInk: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.chipInk

val TrackOff: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.trackOff

val Hl: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.hl

val HlActive: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalWPal.current.hlActive

val Cairo = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_semibold, FontWeight.SemiBold),
    Font(R.font.cairo_bold, FontWeight.Bold),
    Font(R.font.cairo_extrabold, FontWeight.ExtraBold)
)

private fun schemeOf(p: WPal, dark: Boolean) = if (dark) darkColorScheme(
    primary = p.blue,
    onPrimary = Color.White,
    primaryContainer = p.blueSoft,
    onPrimaryContainer = p.ink,
    background = p.bg,
    onBackground = p.ink,
    surface = p.card,
    onSurface = p.ink,
    surfaceVariant = p.card2,
    onSurfaceVariant = p.ink2,
    outline = p.line,
    outlineVariant = p.line,
    error = p.redInk,
    onError = Color.White
) else lightColorScheme(
    primary = p.blue,
    onPrimary = Color.White,
    primaryContainer = p.blueSoft,
    onPrimaryContainer = p.blue,
    background = p.bg,
    onBackground = p.ink,
    surface = p.card,
    onSurface = p.ink,
    surfaceVariant = p.card2,
    onSurfaceVariant = p.ink2,
    outline = p.line,
    outlineVariant = p.line,
    error = p.redInk,
    onError = Color.White
)

private val typo = Typography(
    headlineSmall = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp),
    titleLarge = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 21.sp),
    titleMedium = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    titleSmall = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    bodyLarge = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = Cairo, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp)
)

@Composable
fun WNotesTheme(dark: Boolean, content: @Composable () -> Unit) {
    val pal = if (dark) DarkPal else LightPal
    CompositionLocalProvider(LocalWPal provides pal, LocalDark provides dark) {
        MaterialTheme(colorScheme = schemeOf(pal, dark), typography = typo, content = content)
    }
}

fun isDarkNow(ctx: Context): Boolean = when (Prefs(ctx).themeMode) {
    1 -> false
    2 -> true
    else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
}
