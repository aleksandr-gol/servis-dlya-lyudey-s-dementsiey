package com.carelink.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
    primary = Color(0xFF286B5D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0EEE8),
    onPrimaryContainer = Color(0xFF0B3A2E),
    secondary = Color(0xFF52655E),
    secondaryContainer = Color(0xFFF0EBDD),
    onSecondaryContainer = Color(0xFF51472E),
    background = Color(0xFFF4F6F3),
    surface = Color.White,
    surfaceVariant = Color(0xFFEAF0EB),
    onBackground = Color(0xFF202E28),
    onSurface = Color(0xFF202E28),
    onSurfaceVariant = Color(0xFF58675F),
    outline = Color(0xFF7C8C82),
    outlineVariant = Color(0xFFDCE4DD),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHighest = Color.White,
    surfaceContainerHigh = Color.White,
    error = Color(0xFFC62828),
)

@Composable
fun CareTheme(fontScale: Float = 1f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * fontScale)) {
        MaterialTheme(
            colorScheme = Scheme,
            shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp)),
            typography = Typography(
                displaySmall = TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.SemiBold),
                headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold),
                headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
                titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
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
