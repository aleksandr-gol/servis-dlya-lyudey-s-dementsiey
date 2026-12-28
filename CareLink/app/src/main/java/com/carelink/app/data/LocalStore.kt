package com.carelink.app.data

import android.content.Context
import com.carelink.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** БЛОК: постоянные данные одного телефона, отдельно для каждого локального профиля. */
object LocalStore {
    const val FAMILY_ID = "local"
    private lateinit var context: Context
    private val sp get() = LocalProfiles.preferences(context, "carelink_local")
    val activePrefs get() = sp
    private val currentId = MutableStateFlow("")
    val profileId = currentId.asStateFlow()
    private val familyState = MutableStateFlow<Family?>(null)
    private val reminderState = MutableStateFlow<List<Reminder>>(emptyList())
    private val eventState = MutableStateFlow<List<ReminderEvent>>(emptyList())
    val family = familyState.asStateFlow()
    val reminders = reminderState.asStateFlow()
    val events = eventState.asStateFlow()

    fun initialize(ctx: Context) {
        context = ctx.applicationContext
        familyState.value = readFamily()
        reminderState.value = readArray("reminders") { Reminder.fromJson(it) }
        eventState.value = readArray("events") { j -> ReminderEvent(
            id = j.optString("id"), reminderId = j.optString("reminderId"),
            title = j.optString("title"), icon = j.optString("icon"), status = j.optString("status"),
            ts = j.optLong("ts"), snoozeCount = j.optInt("snoozeCount"), scheduledTime = j.optString("scheduledTime"),
        ) }
        Prefs(context).saveFamily(familyState.value!!)
        if (!sp.getBoolean("demoSeededV1", false)) addExamples()
        currentId.value = LocalProfiles.activeId(context)
    }

    private fun <T> readArray(key: String, decode: (JSONObject) -> T): List<T> {
        val a = JSONArray(sp.getString(key, "[]") ?: "[]")
        return List(a.length()) { decode(a.getJSONObject(it)) }
    }

    private fun readFamily(): Family {
        val j = JSONObject(sp.getString("family", "{}") ?: "{}")
        val contacts = j.optJSONArray("contacts") ?: JSONArray()
        return Family(
            parentUid = j.optString("parentUid", "local"),
            parentName = j.optString("parentName", ""),
            parentPhone = j.optString("parentPhone", ""),
            parentEmail = j.optString("parentEmail", ""),
            childName = j.optString("childName", ""),
            childPhone = j.optString("childPhone", ""),
            exitPin = j.optString("exitPin", "0000"),
            missAfterMinutes = j.optInt("missAfterMinutes", 15),
            snoozeMinutes = j.optInt("snoozeMinutes", 10),
            maxSnoozes = j.optInt("maxSnoozes", 3),
            speechRate = j.optDouble("speechRate", 0.85),
            fontScale = j.optDouble("fontScale", 1.3),
            notifySms = false, notifyEmail = false,
            contacts = List(contacts.length()) { i -> contacts.getJSONObject(i).let {
                Contact(it.optString("name"), it.optString("phone"), it.optString("emoji", "👤"))
            } },
        )
    }

    @Synchronized fun updateFamily(fields: Map<String, Any?>) {
        val j = JSONObject(sp.getString("family", "{}") ?: "{}")
        fields.forEach { (k, v) -> j.put(k, JSONObject.wrap(v)) }
        sp.edit().putString("family", j.toString()).apply()
        familyState.value = readFamily()
        Prefs(context).saveFamily(familyState.value!!)
    }

    @Synchronized fun saveReminder(r: Reminder) {
        val saved = if (r.id.isBlank()) r.copy(id = UUID.randomUUID().toString()) else r
        writeReminders((reminderState.value.filterNot { it.id == saved.id } + saved)
            .sortedWith(compareBy({ it.hour }, { it.minute })))
    }

    @Synchronized fun deleteReminder(id: String) {
        writeReminders(reminderState.value.filterNot { it.id == id })
    }

    private fun writeReminders(list: List<Reminder>) {
        sp.edit().putString("reminders", JSONArray(list.map { it.toJson() }).toString()).apply()
        ReminderScheduler.syncAll(context, list)
        reminderState.value = list
    }

    /** Одноразовое наполнение: пользовательские записи остаются без изменений. */
    @Synchronized fun addExamples() {
        val now = System.currentTimeMillis()
        writeReminders(reminderState.value.filterNot { DemoData.isDemo(it.id) } + DemoData.reminders())
        writeEvents((eventState.value.filterNot { DemoData.isDemo(it.id) || DemoData.isDemo(it.reminderId) } +
            DemoData.events(now)).sortedByDescending { it.ts })
        sp.edit().putBoolean("demoSeededV1", true).apply()
    }

    @Synchronized fun clearExampleStatistics() {
        writeEvents(eventState.value.filterNot { DemoData.isDemo(it.id) || DemoData.isDemo(it.reminderId) })
        sp.edit().putBoolean("demoSeededV1", true).apply()
    }

    @Synchronized fun removeExamples() {
        writeReminders(reminderState.value.filterNot { DemoData.isDemo(it.id) })
        writeEvents(eventState.value.filterNot { DemoData.isDemo(it.id) || DemoData.isDemo(it.reminderId) })
        sp.edit().putBoolean("demoSeededV1", true).apply()
    }

    @Synchronized fun logEvent(e: ReminderEvent) {
        // Keep the full week even when there are more than 200 events in it.
        val cutoff = java.time.LocalDate.now().minusDays(6)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val list = (listOf(e.copy(id = UUID.randomUUID().toString())) + eventState.value)
            .filterIndexed { index, item -> index < 200 || item.ts >= cutoff }
        writeEvents(list)
    }

    private fun writeEvents(list: List<ReminderEvent>) {
        sp.edit().putString("events", JSONArray(list.map { event ->
            JSONObject(event.toMap()).put("id", event.id)
        }).toString()).apply()
        eventState.value = list
    }
}
