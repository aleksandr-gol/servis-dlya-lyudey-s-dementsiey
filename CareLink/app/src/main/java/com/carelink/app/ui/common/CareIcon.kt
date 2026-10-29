package com.carelink.app.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.carelink.app.R

/** Persisted emoji keys remain compatible with existing reminders and contacts. */
fun symbolResource(key: String): Int = when (key) {
    "💊" -> R.drawable.ic_lucide_pill
    "🍽️" -> R.drawable.ic_lucide_utensils
    "💧" -> R.drawable.ic_lucide_droplet
    "🚶" -> R.drawable.ic_lucide_footprints
    "😴" -> R.drawable.ic_lucide_moon
    "🩺" -> R.drawable.ic_lucide_stethoscope
    "📞" -> R.drawable.ic_lucide_phone
    "🚿" -> R.drawable.ic_lucide_shower_head
    "🦷" -> R.drawable.ic_lucide_toothbrush
    "🧥" -> R.drawable.ic_lucide_shirt
    "🐱" -> R.drawable.ic_lucide_cat
    "🗑️" -> R.drawable.ic_lucide_trash
    "🔑" -> R.drawable.ic_lucide_key
    "⭐" -> R.drawable.ic_lucide_star
    "❤️", "👨‍👩‍👧" -> R.drawable.ic_lucide_heart
    "🧓" -> R.drawable.ic_lucide_user
    "✅" -> R.drawable.ic_lucide_check
    "⏰" -> R.drawable.ic_lucide_clock
    "⚠️" -> R.drawable.ic_lucide_triangle_alert
    else -> R.drawable.ic_lucide_bell
}

fun symbolLabel(key: String): String = when (key) {
    "💊" -> "Лекарства"; "🍽️" -> "Еда"; "💧" -> "Вода"
    "🚶" -> "Прогулка"; "😴" -> "Сон"; "🩺" -> "Здоровье"
    "📞" -> "Звонок"; "🚿" -> "Душ"; "🦷" -> "Чистка зубов"
    "🧥" -> "Одежда"; "🐱" -> "Питомец"; "🗑️" -> "Уборка"
    "🔑" -> "Ключи"; "⭐" -> "Важное"; else -> "Напоминание"
}

@Composable
fun CareIcon(@DrawableRes resource: Int, description: String? = null, modifier: Modifier = Modifier,
             tint: Color = LocalContentColor.current) {
    Icon(painterResource(resource), description, modifier, tint)
}

@Composable
fun ReminderSymbol(key: String, modifier: Modifier = Modifier, description: String? = null) {
    CareIcon(symbolResource(key), description, modifier)
}
