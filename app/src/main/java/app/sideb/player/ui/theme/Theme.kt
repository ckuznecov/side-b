package app.sideb.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class SideBColorPalette(
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val outline: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
) {
    fun withAccent(accentColor: Color): SideBColorPalette {
        val contrastOnAccent = if (accentColor.luminance() > 0.40f) {
            Color(0xFF140F0A)
        } else {
            Color(0xFFF8F9FA)
        }
        return copy(
            accent = accentColor,
            accentDim = accentColor.copy(alpha = 0.16f),
            onAccent = contrastOnAccent
        )
    }
}

val DefaultSideBColorPalette = SideBColorPalette(
    background = Color(0xFF0B0C10),
    surfaceCard = Color(0xFF14161D),
    surfaceElevated = Color(0xFF1C1F28),
    outline = Color(0xFF262A36),
    accent = Color(0xFFE8A153),
    accentDim = Color(0x28E8A153),
    onAccent = Color(0xFF15100A),
    textPrimary = Color(0xFFF5F6F8),
    textSecondary = Color(0xFF9BA1AE),
    textMuted = Color(0xFF777F90)
)

val AmoledSideBColorPalette = SideBColorPalette(
    background = Color(0xFF000000),
    surfaceCard = Color(0xFF0B0C0F),
    surfaceElevated = Color(0xFF14161C),
    outline = Color(0xFF20242E),
    accent = Color(0xFFE8A153),
    accentDim = Color(0x28E8A153),
    onAccent = Color(0xFF15100A),
    textPrimary = Color(0xFFF5F6F8),
    textSecondary = Color(0xFF9BA1AE),
    textMuted = Color(0xFF777F90)
)

val LocalSideBColors = compositionLocalOf { DefaultSideBColorPalette }

object SideBColors {
    val DefaultAccent = Color(0xFFE8A153)

    val Background: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.background

    val SurfaceCard: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.surfaceCard

    val SurfaceElevated: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.surfaceElevated

    val Outline: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.outline

    val Accent: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.accent

    val AccentDim: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.accentDim

    val OnAccent: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.onAccent

    val TextPrimary: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.textPrimary

    val TextSecondary: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.textSecondary

    val TextMuted: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.textMuted
}

private fun buildSideBColorScheme(palette: SideBColorPalette) = darkColorScheme(
    primary = palette.accent,
    onPrimary = palette.onAccent,
    primaryContainer = palette.accentDim,
    onPrimaryContainer = palette.accent,
    background = palette.background,
    onBackground = palette.textPrimary,
    surface = palette.surfaceCard,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.surfaceElevated,
    onSurfaceVariant = palette.textSecondary,
    outline = palette.outline,
    outlineVariant = palette.surfaceElevated
)

private val SideBTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)

@Composable
fun SideBTheme(
    amoledMode: Boolean = false,
    accentOverride: Color? = null,
    content: @Composable () -> Unit
) {
    val basePalette = if (amoledMode) AmoledSideBColorPalette else DefaultSideBColorPalette
    val resolvedPalette = if (accentOverride != null) {
        basePalette.withAccent(accentOverride)
    } else {
        basePalette
    }

    CompositionLocalProvider(LocalSideBColors provides resolvedPalette) {
        MaterialTheme(
            colorScheme = buildSideBColorScheme(resolvedPalette),
            typography = SideBTypography,
            content = content
        )
    }
}
