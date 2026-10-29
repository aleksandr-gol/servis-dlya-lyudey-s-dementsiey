package com.carelink.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

// ═══════════════════════════════════════════════════════════════════════
// БЛОК: Тема оформления.
// Спокойная тёплая палитра с высоким контрастом. Цвета статусов
// (зелёный «сделано», жёлтый «позже», красный «пропуск/SOS») одинаковы
// во всём приложении. fontScale позволяет родителю увеличить текст
// на детском экране.
// ═══════════════════════════════════════════════════════════════════════
object CareColors {
    val Done = Color(0xFF2E7D32)
    val Snooze = Color(0xFFF2A900)
    val Missed = Color(0xFFC62828)
    val Sos = Color(0xFFD32F2F)
    val AlertBg = Color(0xFFFFF4E0)
}

private val Scheme = lightColorScheme(
    primary = Color(0xFF294B3B),
    onPrimary = Color(0xFFFFFDF7),
    primaryContainer = Color(0xFFE5E8D8),
    onPrimaryContainer = Color(0xFF263E30),
    secondary = Color(0xFF52655E),
    secondaryContainer = Color(0xFFF0EBDD),
    onSecondaryContainer = Color(0xFF51472E),
    background = Color(0xFFF5F2EA),
    surface = Color(0xFFFFFDF7),
    surfaceVariant = Color(0xFFECECDF),
    onBackground = Color(0xFF26352B),
    onSurface = Color(0xFF26352B),
    onSurfaceVariant = Color(0xFF666C60),
    outline = Color(0xFF7C8C82),
    outlineVariant = Color(0xFFDCE4DD),
    surfaceContainer = Color(0xFFFFFDF7),
    surfaceContainerLow = Color(0xFFFFFDF7),
    surfaceContainerHighest = Color(0xFFFFFDF7),
    surfaceContainerHigh = Color(0xFFFFFDF7),
    error = Color(0xFFC62828),
)

@Composable
fun CareTheme(fontScale: Float = 1f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * fontScale)) {
        MaterialTheme(
            colorScheme = Scheme,
            shapes = Shapes(small = RoundedCornerShape(16.dp), medium = RoundedCornerShape(24.dp), large = RoundedCornerShape(28.dp)),
            typography = Typography(
                displaySmall = TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Normal, fontFamily = FontFamily.Serif),
                headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal, fontFamily = FontFamily.Serif),
                headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal, fontFamily = FontFamily.Serif),
                titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Normal, fontFamily = FontFamily.Serif),
                titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
                bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 26.sp),
                bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
                bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
            ),
            content = content,
        )
    }
}
