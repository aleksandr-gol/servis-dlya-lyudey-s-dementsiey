package com.carelink.app.data

import android.content.Context
import org.json.JSONArray

// ═══════════════════════════════════════════════════════════════════════
// БЛОК: Локальное хранилище устройства (SharedPreferences)
// • роль устройства и id семьи;
// • офлайн-кэш напоминаний — будильник работает даже без интернета;
// • «ожидающие» напоминания (сработали, но ещё не подтверждены) и счётчик
//   откладываний для каждого;
// • кэш настроек, заданных родителем (скорость речи, «позже через N минут»…).
// ═══════════════════════════════════════════════════════════════════════
class Prefs(context: Context) {
    private val sp = if (Repo.localMode) LocalProfiles.preferences(context, "carelink")
        else context.applicationContext.getSharedPreferences("carelink", Context.MODE_PRIVATE)

    // ── Роль и семья ──
    var role: Role?
        get() = sp.getString("role", null)?.let { runCatching { Role.valueOf(it) }.getOrNull() }
        set(v) { sp.edit().putString("role", v?.name).apply() }

    var familyId: String?
        get() = sp.getString("familyId", null)
        set(v) { sp.edit().putString("familyId", v).apply() }

    // ── Кэш напоминаний ──
    var reminders: List<Reminder>
        get() = runCatching {
            val a = JSONArray(sp.getString("reminders", "[]"))
            List(a.length()) { Reminder.fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        set(v) { sp.edit().putString("reminders", JSONArray(v.map { it.toJson() }).toString()).apply() }

    var scheduledIds: Set<String>
        get() = sp.getStringSet("scheduled", emptySet())?.toSet() ?: emptySet()
        set(v) { sp.edit().putStringSet("scheduled", v).apply() }

    // ── Ожидающие подтверждения: ключ p_<id> → сколько раз уже отложено ──
    fun pendingCount(id: String): Int? = if (sp.contains("p_$id")) sp.getInt("p_$id", 0) else null
    // Positive deadline = no response, negative = snoozed. Persist with the count.
    fun deadline(id: String) = sp.getLong("due_$id", 0L)
    fun setPending(id: String, count: Int, deadline: Long) {
        sp.edit().putInt("p_$id", count).putLong("due_$id", deadline).commit()
    }
    fun removePending(id: String) { sp.edit().remove("p_$id").remove("due_$id").commit() }

    // ── Однократные напоминания, которые уже показаны ──
    fun wasFired(id: String) = sp.getBoolean("fired_$id", false)
    fun markFired(id: String) { sp.edit().putBoolean("fired_$id", true).apply() }

    // ── Кэш настроек от родителя ──
    val snoozeMinutes: Int get() = sp.getInt("snooze", 10)
    val missAfterMinutes: Int get() = sp.getInt("missAfter", 15)
    val maxSnoozes: Int get() = sp.getInt("maxSnoozes", 3)
    val speechRate: Float get() = sp.getFloat("speechRate", 0.85f)
    val fontScale: Float get() = sp.getFloat("fontScale", 1.3f)
    val childName: String get() = sp.getString("childName", "").orEmpty()

    fun saveFamily(f: Family) {
        sp.edit()
            .putInt("snooze", f.snoozeMinutes)
            .putInt("missAfter", f.missAfterMinutes)
            .putInt("maxSnoozes", f.maxSnoozes)
            .putFloat("speechRate", f.speechRate.toFloat())
            .putFloat("fontScale", f.fontScale.toFloat())
            .putString("childName", f.childName)
            .apply()
    }

    fun clear() { sp.edit().clear().commit() }
}
