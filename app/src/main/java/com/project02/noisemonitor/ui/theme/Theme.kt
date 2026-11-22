package com.project02.noisemonitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MonitorColors {
    val Canvas = Color(0xFF0B1120)
    val SurfaceCard = Color(0xFF131C31)
    val SurfaceElevated = Color(0xFF1B2742)
    val BorderSubtle = Color(0xFF263554)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val QuietGreen = Color(0xFF22C55E)
    val ModerateAmber = Color(0xFFF59E0B)
    val LoudRed = Color(0xFFEF4444)
    val PausedSlate = Color(0xFF94A3B8)

    val ActionSilence = Color(0xFFDC2626)
    val ActionPause = Color(0xFFD97706)
    val ActionResume = Color(0xFF0D9488)
    val ActionVoice = Color(0xFF0284C7)
    val AccentSky = Color(0xFF38BDF8)
}

private val DarkMonitorColorScheme = darkColorScheme(
    primary = MonitorColors.AccentSky,
    onPrimary = Color(0xFF062033),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = MonitorColors.ActionResume,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = MonitorColors.ModerateAmber,
    onTertiary = Color(0xFF3B2100),
    background = MonitorColors.Canvas,
    onBackground = MonitorColors.TextPrimary,
    surface = MonitorColors.SurfaceCard,
    onSurface = MonitorColors.TextPrimary,
    surfaceVariant = MonitorColors.SurfaceElevated,
    onSurfaceVariant = MonitorColors.TextSecondary,
    outline = MonitorColors.BorderSubtle,
    error = MonitorColors.LoudRed,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

private val MonitorTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 54.sp,
        lineHeight = 60.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun NoiseMonitorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkMonitorColorScheme,
        typography = MonitorTypography,
        content = content
    )
}
