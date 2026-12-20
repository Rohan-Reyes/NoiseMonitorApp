package com.project02.noisemonitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * "Classroom paper" palette: warm off-white with ink-black controls, so the app reads well in a
 * bright room. The level colours are the same in the app, the built-in web page and the board's LEDs.
 */
object MonitorColors {
    val Paper = Color(0xFFF4F1EA)
    val Card = Color(0xFFFFFDF8)
    val Ink = Color(0xFF1D1B16)
    val Soft = Color(0xFF6B665B)
    val Line = Color(0xFFDDD6C8)

    val Quiet = Color(0xFF2F7D4F)
    val Moderate = Color(0xFFB7791F)
    val Loud = Color(0xFFC2412D)
    val Paused = Color(0xFF6B665B)

    val WarnBg = Color(0xFFFBE9E5)
    val WarnInk = Color(0xFF7A2416)
    val NoteBg = Color(0xFFF6EBD3)
    val NoteInk = Color(0xFF5C3F0B)
    val Focus = Color(0xFFE0A526)
}

private val PaperScheme = lightColorScheme(
    primary = MonitorColors.Ink,
    onPrimary = Color.White,
    primaryContainer = MonitorColors.NoteBg,
    onPrimaryContainer = MonitorColors.Ink,
    secondary = MonitorColors.Quiet,
    onSecondary = Color.White,
    tertiary = MonitorColors.Moderate,
    background = MonitorColors.Paper,
    onBackground = MonitorColors.Ink,
    surface = MonitorColors.Card,
    onSurface = MonitorColors.Ink,
    surfaceVariant = MonitorColors.Paper,
    onSurfaceVariant = MonitorColors.Soft,
    outline = MonitorColors.Line,
    error = MonitorColors.Loud,
    onError = Color.White,
    errorContainer = MonitorColors.WarnBg,
    onErrorContainer = MonitorColors.WarnInk
)

private val MonitorTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 88.sp, lineHeight = 88.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-3).sp, fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(
        fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp, fontFamily = FontFamily.Default
    )
)

@Composable
fun NoiseMonitorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PaperScheme, typography = MonitorTypography, content = content)
}
