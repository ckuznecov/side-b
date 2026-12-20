package app.sideb.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SideBColors {
    val Background = Color(0xFF0E0F12)
    val SurfaceCard = Color(0xFF181A20)
    val SurfaceElevated = Color(0xFF21242C)
    val Outline = Color(0xFF2A2E38)
    val Accent = Color(0xFFE59A4B)
    val AccentDim = Color(0x26E59A4B)
    val OnAccent = Color(0xFF140F0A)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF949AA6)
    val TextMuted = Color(0xFF666C78)
}

private val SideBDarkColorScheme = darkColorScheme(
    primary = SideBColors.Accent,
    onPrimary = SideBColors.OnAccent,
    primaryContainer = SideBColors.AccentDim,
    onPrimaryContainer = SideBColors.Accent,
    background = SideBColors.Background,
    onBackground = SideBColors.TextPrimary,
    surface = SideBColors.SurfaceCard,
    onSurface = SideBColors.TextPrimary,
    surfaceVariant = SideBColors.SurfaceElevated,
    onSurfaceVariant = SideBColors.TextSecondary,
    outline = SideBColors.Outline,
    outlineVariant = SideBColors.SurfaceElevated
)

private val SideBTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun SideBTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SideBDarkColorScheme,
        typography = SideBTypography,
        content = content
    )
}
