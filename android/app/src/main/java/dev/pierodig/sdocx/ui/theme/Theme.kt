package dev.pierodig.sdocx.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pierodig.sdocx.R

/** Colori del design system (design-system/tokens.css), tema chiaro e scuro. */
@Immutable
data class SdocxColors(
    val paper: Color, val surface: Color, val sheet: Color, val line: Color,
    val ink: Color, val muted: Color, val accent: Color, val accentInk: Color,
    val good: Color, val warn: Color, val bad: Color,
)

val LightColors = SdocxColors(
    paper = Color(0xFFF3F5F9), surface = Color(0xFFFFFFFF), sheet = Color(0xFFE7EBF2), line = Color(0xFFD5DBE6),
    ink = Color(0xFF18202E), muted = Color(0xFF5D6878), accent = Color(0xFF1F4FD8), accentInk = Color(0xFFFFFFFF),
    good = Color(0xFF1C7A4A), warn = Color(0xFFA15C00), bad = Color(0xFFB3261E),
)
val DarkColors = SdocxColors(
    paper = Color(0xFF12161D), surface = Color(0xFF1A202A), sheet = Color(0xFF0C1016), line = Color(0xFF2C3545),
    ink = Color(0xFFE8ECF3), muted = Color(0xFF9AA6B8), accent = Color(0xFF7EA2FF), accentInk = Color(0xFF0C1220),
    good = Color(0xFF5FCF95), warn = Color(0xFFF0B35A), bad = Color(0xFFFF8A80),
)

val PlexSans = FontFamily(
    Font(R.font.plex_sans_regular, FontWeight.Normal),
    Font(R.font.plex_sans_medium, FontWeight.Medium),
    Font(R.font.plex_sans_semibold, FontWeight.SemiBold),
)
val PlexMono = FontFamily(
    Font(R.font.plex_mono_regular, FontWeight.Normal),
    Font(R.font.plex_mono_medium, FontWeight.Medium),
)

val LocalSdocxColors = staticCompositionLocalOf { LightColors }

object Sdocx {
    val colors: SdocxColors @Composable get() = LocalSdocxColors.current
    val radius = RoundedCornerShape(6.dp)
    val radiusLg = RoundedCornerShape(8.dp)
    val radiusXl = RoundedCornerShape(10.dp)
    val pill = RoundedCornerShape(999.dp)
    val mono = TextStyle(fontFamily = PlexMono, fontSize = 12.5.sp)
    val chip = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 11.sp)
}

@Composable
fun SdocxTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.accentInk, background = c.paper, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.paper, onSurfaceVariant = c.muted,
        outline = c.line, outlineVariant = c.line, error = c.bad, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.paper, secondaryContainer = c.paper,
        onSecondaryContainer = c.ink,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.accentInk, background = c.paper, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.paper, onSurfaceVariant = c.muted,
        outline = c.line, outlineVariant = c.line, error = c.bad, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.paper, secondaryContainer = c.paper,
        onSecondaryContainer = c.ink,
    )
    val base = Typography()
    fun TextStyle.plex() = copy(fontFamily = PlexSans)
    val type = Typography(
        displayLarge = base.displayLarge.plex(), displayMedium = base.displayMedium.plex(), displaySmall = base.displaySmall.plex(),
        headlineLarge = base.headlineLarge.plex(), headlineMedium = base.headlineMedium.plex(), headlineSmall = base.headlineSmall.plex(),
        titleLarge = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = (-0.18).sp),
        titleMedium = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        titleSmall = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.Medium, fontSize = 14.sp),
        bodyLarge = TextStyle(fontFamily = PlexSans, fontSize = 15.sp, lineHeight = 21.75.sp),
        bodyMedium = TextStyle(fontFamily = PlexSans, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = PlexSans, fontSize = 12.5.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.Medium, fontSize = 14.sp),
        labelMedium = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.Medium, fontSize = 13.sp),
        labelSmall = TextStyle(fontFamily = PlexSans, fontSize = 12.sp),
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(10.dp), extraLarge = RoundedCornerShape(10.dp),
    )
    CompositionLocalProvider(LocalSdocxColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
    }
}
