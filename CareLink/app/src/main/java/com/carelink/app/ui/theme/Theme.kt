package com.carelink.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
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
    primary = Color(0xFF1F6F5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFEBDF),
    onPrimaryContainer = Color(0xFF0B3A2E),
    secondary = Color(0xFFB85C1E),
    secondaryContainer = Color(0xFFFFE2CC),
    onSecondaryContainer = Color(0xFF3D1C05),
    background = Color(0xFFFBF8F3),
    surface = Color.White,
    surfaceVariant = Color(0xFFF1ECE4),
    error = Color(0xFFC62828),
)

@Composable
fun CareTheme(fontScale: Float = 1f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * fontScale)) {
        MaterialTheme(colorScheme = Scheme, content = content)
    }
}
