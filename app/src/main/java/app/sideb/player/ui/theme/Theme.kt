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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class SideBColorPalette(
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val surfaceRecessed: Color,
    val outline: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val error: Color = Color(0xFFE86C6C),
    val errorSoft: Color = Color(0xFFFFA8A8),
    val errorContainer: Color = Color(0xFF2D1B1C),
    val errorOutline: Color = Color(0xFF633639),
    val onErrorContainer: Color = Color(0xFFFFD0D0),
    val errorAction: Color = Color(0xFFC23B40),
    val errorDismissBackground: Color = Color(0xFF471E22),
    val errorDismissIcon: Color = Color(0xFFFFB4B4)
) {
    fun withAccent(accentColor: Color): SideBColorPalette {
        val contrastOnAccent = if (accentColor.luminance() > 0.38f) {
            Color(0xFF140B06)
        } else {
            Color(0xFFF6F5F1)
        }
        return copy(
            accent = accentColor,
            accentDim = accentColor.copy(alpha = 0.16f),
            onAccent = contrastOnAccent
        )
    }
}

val DefaultSideBColorPalette = SideBColorPalette(
    background = Color(0xFF0C0C0E),
    surfaceCard = Color(0xFF151519),
    surfaceElevated = Color(0xFF1E1F25),
    surfaceRecessed = Color(0xFF09090B),
    outline = Color(0xFF2A2B33),
    accent = Color(0xFFFF6B2C),
    accentDim = Color(0x26FF6B2C),
    onAccent = Color(0xFF140A05),
    textPrimary = Color(0xFFF4F3EF),
    textSecondary = Color(0xFF9C9B96),
    textMuted = Color(0xFF6C6B67)
)

val AmoledSideBColorPalette = SideBColorPalette(
    background = Color(0xFF000000),
    surfaceCard = Color(0xFF0B0B0D),
    surfaceElevated = Color(0xFF141519),
    surfaceRecessed = Color(0xFF000000),
    outline = Color(0xFF202128),
    accent = Color(0xFFFF6B2C),
    accentDim = Color(0x26FF6B2C),
    onAccent = Color(0xFF140A05),
    textPrimary = Color(0xFFF4F3EF),
    textSecondary = Color(0xFF9C9B96),
    textMuted = Color(0xFF6C6B67)
)

val LocalSideBColors = compositionLocalOf { DefaultSideBColorPalette }

object SideBColors {
    val DefaultAccent = Color(0xFFFF6B2C)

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

    val SurfaceRecessed: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.surfaceRecessed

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

    val Error: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.error

    val ErrorSoft: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.errorSoft

    val ErrorContainer: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.errorContainer

    val ErrorOutline: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.errorOutline

    val OnErrorContainer: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.onErrorContainer

    val ErrorAction: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.errorAction

    val ErrorDismissBackground: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.errorDismissBackground

    val ErrorDismissIcon: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalSideBColors.current.errorDismissIcon
}

object SideBTextStyles {
    val monoTime = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    )

    val monoBadge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
        fontFeatureSettings = "tnum"
    )

    val monoMicro = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 9.5.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    )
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
    outlineVariant = palette.surfaceElevated,
    error = palette.error,
    errorContainer = palette.errorContainer,
    onErrorContainer = palette.onErrorContainer
)

private val SideBTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.35).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.5.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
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
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.35.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun SideBTheme(
    amoledMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val resolvedPalette = if (amoledMode) AmoledSideBColorPalette else DefaultSideBColorPalette

    CompositionLocalProvider(LocalSideBColors provides resolvedPalette) {
        MaterialTheme(
            colorScheme = buildSideBColorScheme(resolvedPalette),
            typography = SideBTypography,
            content = content
        )
    }
}
