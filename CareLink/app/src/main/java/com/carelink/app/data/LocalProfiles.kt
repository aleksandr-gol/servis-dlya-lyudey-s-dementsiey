package com.carelink.app.data

import android.content.Context
import android.content.SharedPreferences
import com.carelink.app.reminder.ReminderScheduler
import org.json.JSONObject
import java.util.UUID

/** Profiles share the device, but only the selected profile owns Android alarms. */
object LocalProfiles {
    private const val ORIGINAL = "original"
    private const val ACTIVE = "active"
    private const val NAME = "name_"

    private fun directory(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("carelink_profiles", Context.MODE_PRIVATE)

    fun activeId(ctx: Context) = directory(ctx).getString(ACTIVE, ORIGINAL) ?: ORIGINAL

    // Keep both original XML files in place so upgrades don't copy or reset user data.
    fun preferences(ctx: Context, baseName: String, id: String = activeId(ctx)): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(
            if (id == ORIGINAL) baseName else "${baseName}_$id", Context.MODE_PRIVATE
        )

    fun names(ctx: Context): Map<String, String> = buildMap {
        put(ORIGINAL, "Основной")
        directory(ctx).all.forEach { (key, value) ->
            if (key.startsWith(NAME) && value is String) put(key.removePrefix(NAME), value)
        }
    }

    fun activeName(ctx: Context) = names(ctx).getValue(activeId(ctx))

    /** Returns a user-facing error, or null once the new profile is active. */
    @Synchronized
    fun open(ctx: Context, target: String?, name: String, pin: String): String? {
        val profiles = names(ctx)
        val label = name.trim()
        val id = target ?: UUID.randomUUID().toString()
        if (target == null) {
            if (label.isBlank()) return "Введите имя профиля."
            if (profiles.values.any { it.equals(label, ignoreCase = true) }) return "Это имя уже занято."
            if (pin.length !in 4..6 || !pin.all(Char::isDigit)) return "Введите от 4 до 6 цифр."
        } else {
            if (target !in profiles) return "Профиль не найден."
            val json = preferences(ctx, "carelink_local", target).getString("family", "{}")
            if (JSONObject(json ?: "{}").optString("exitPin", "0000") != pin) return "Неверный PIN."
        }
        val old = Prefs(ctx)
        if (old.reminders.any { old.pendingCount(it.id) != null }) {
            return "Сначала ответьте на текущее или отложенное напоминание."
        }
        val edit = directory(ctx).edit().putString(ACTIVE, id)
        if (target == null) {
            val family = JSONObject().put("exitPin", pin)
            if (!preferences(ctx, "carelink_local", id).edit()
                    .putString("family", family.toString()).putBoolean("demoSeededV1", true).commit()
            ) return "Не удалось сохранить профиль."
            edit.putString(NAME + id, label)
        }
        ReminderScheduler.syncAll(ctx, emptyList())
        edit.apply()
        Prefs(ctx).apply {
            familyId = LocalStore.FAMILY_ID
            role = Role.PARENT
        }
        LocalStore.initialize(ctx)
        ReminderScheduler.syncAll(ctx, LocalStore.reminders.value)
        return null
    }
}
