package app.sparebirds.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.sparebirds.R
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.design.SpareBirdsRadius
import app.sparebirds.design.SpareBirdsType

object SpareBirdsFonts {
    /** Alfa Slab One: only time-slot boards, the wordmark and big numbers. */
    val slab = FontFamily(Font(R.font.alfaslabone_regular, FontWeight.Normal))

    /** Hind: all other UI text. */
    val hind = FontFamily(
        Font(R.font.hind_regular, FontWeight.Normal),
        Font(R.font.hind_medium, FontWeight.Medium),
        Font(R.font.hind_semibold, FontWeight.SemiBold),
        Font(R.font.hind_bold, FontWeight.Bold),
    )
}

/** Mockup-only colours that aren't tokens (tinted fills derived from the token palette). */
object Tint {
    val segTrack = Color(0xFFE2E6EF)
    val segBadge = Color(0xFFD3D9E6)
    val soft = Color(0xFFF4F6FA)
    val guest = Color(0xFFFFF6DC)
    val info = Color(0xFFE8EDFB)
    val checkOn = Color(0xFFF3F6FE)
    val heroText = Color(0xFFD2DAF5)
    val weekBar = Color(0xFFC9D3F2)
    val missLine = Color(0xFFF0C4C1)
    val muted = Color(0xFFE9ECF3)
    val verifiedOnBoard = Color(0xFF9BE3B9)
    val scrim = Color(0x8C0D142D)
    val progressOff = Color(0xFFD5DBE7)
}

private fun hind(size: Float, weight: FontWeight, line: Float, tracking: Float = 0f) = TextStyle(
    fontFamily = SpareBirdsFonts.hind,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * line).sp,
    letterSpacing = tracking.em,
)

private val typography = Typography(
    displayLarge = TextStyle(fontFamily = SpareBirdsFonts.slab, fontSize = SpareBirdsType.displaySize, lineHeight = 36.sp),
    displayMedium = TextStyle(fontFamily = SpareBirdsFonts.slab, fontSize = 30.sp, lineHeight = 32.sp),
    displaySmall = TextStyle(fontFamily = SpareBirdsFonts.slab, fontSize = 20.sp, lineHeight = 22.sp),
    headlineLarge = hind(26f, FontWeight.Bold, 1.15f, -0.015f),
    headlineMedium = hind(22f, FontWeight.Bold, 1.2f, -0.01f),
    headlineSmall = hind(20f, FontWeight.Bold, 1.25f),
    titleLarge = hind(22f, FontWeight.Bold, 1.2f, -0.01f),
    titleMedium = hind(17f, FontWeight.Bold, 1.3f),
    titleSmall = hind(15f, FontWeight.Bold, 1.3f),
    bodyLarge = hind(16f, FontWeight.Normal, 1.5f),
    bodyMedium = hind(14.5f, FontWeight.Normal, 1.45f),
    bodySmall = hind(13f, FontWeight.Medium, 1.35f),
    labelLarge = hind(15f, FontWeight.SemiBold, 1.3f),
    labelMedium = hind(14f, FontWeight.SemiBold, 1.35f),
    labelSmall = hind(12.5f, FontWeight.SemiBold, 1.3f),
)

private val colors = lightColorScheme(
    primary = C.board,
    onPrimary = Color.White,
    primaryContainer = C.bizBg,
    onPrimaryContainer = C.board,
    secondary = C.yellow,
    onSecondary = C.yellowInk,
    secondaryContainer = C.yellow,
    onSecondaryContainer = C.yellowInk,
    tertiary = C.ok,
    onTertiary = Color.White,
    background = C.ground,
    onBackground = C.ink,
    surface = C.surface,
    onSurface = C.ink,
    surfaceVariant = Tint.soft,
    onSurfaceVariant = C.ink2,
    surfaceContainerLowest = C.surface,
    surfaceContainerLow = C.surface,
    surfaceContainer = C.surface,
    surfaceContainerHigh = C.surface,
    surfaceContainerHighest = Tint.segTrack,
    surfaceTint = Color.Transparent,
    outline = C.line2,
    outlineVariant = C.line,
    error = C.bad,
    onError = Color.White,
    scrim = Tint.scrim,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(SpareBirdsRadius.board),
    small = RoundedCornerShape(SpareBirdsRadius.control),
    medium = RoundedCornerShape(SpareBirdsRadius.card),
    large = RoundedCornerShape(16),
    extraLarge = RoundedCornerShape(SpareBirdsRadius.sheet),
)

@Composable
fun SpareBirdsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
}
