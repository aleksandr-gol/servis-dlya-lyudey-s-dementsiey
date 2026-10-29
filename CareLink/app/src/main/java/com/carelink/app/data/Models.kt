package com.carelink.app.data

import com.google.firebase.firestore.DocumentSnapshot
import org.json.JSONArray
import org.json.JSONObject

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Роли аккаунтов
// PARENT — родительский (полный функционал и контроль),
// CHILD  — детский (простой экран для человека с деменцией).
// ═══════════════════════════════════════════════════════════════════════
enum class Role { PARENT, CHILD }

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. Напоминание
// days: 1=Пн … 7=Вс. Пустой список — однократное напоминание на dateMillis.
// text — то, что будет произнесено вслух (если пусто — читается title).
// Ручное преобразование в Map/JSON: нужно и для Firestore, и для
// офлайн-кэша, из которого будильник берёт текст даже без интернета.
// ═══════════════════════════════════════════════════════════════════════
data class Reminder(
    val id: String = "",
    val title: String = "",
    val text: String = "",
    val icon: String = "💊",
    val hour: Int = 9,
    val minute: Int = 0,
    val days: List<Int> = emptyList(),
    val dateMillis: Long = 0L,
    val speak: Boolean = true,
    val active: Boolean = true,
) {
    val timeText: String get() = "%02d:%02d".format(hour, minute)
    val oneTime: Boolean get() = days.isEmpty()
    fun speechText(): String = text.ifBlank { title }

    fun toMap(): Map<String, Any> = mapOf(
        "title" to title, "text" to text, "icon" to icon,
        "hour" to hour, "minute" to minute, "days" to days,
        "dateMillis" to dateMillis, "speak" to speak, "active" to active,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("text", text); put("icon", icon)
        put("hour", hour); put("minute", minute); put("days", JSONArray(days))
        put("dateMillis", dateMillis); put("speak", speak); put("active", active)
    }

    companion object {
        fun fromDoc(d: DocumentSnapshot) = Reminder(
            id = d.id,
            title = d.getString("title").orEmpty(),
            text = d.getString("text").orEmpty(),
            icon = d.getString("icon") ?: "💊",
            hour = d.getLong("hour")?.toInt() ?: 9,
            minute = d.getLong("minute")?.toInt() ?: 0,
            days = (d.get("days") as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
            dateMillis = d.getLong("dateMillis") ?: 0L,
            speak = d.getBoolean("speak") ?: true,
            active = d.getBoolean("active") ?: true,
        )

        fun fromJson(o: JSONObject) = Reminder(
            id = o.optString("id"),
            title = o.optString("title"),
            text = o.optString("text"),
            icon = o.optString("icon", "💊"),
            hour = o.optInt("hour", 9),
            minute = o.optInt("minute", 0),
            days = o.optJSONArray("days")?.let { a -> List(a.length()) { a.getInt(it) } } ?: emptyList(),
            dateMillis = o.optLong("dateMillis", 0L),
            speak = o.optBoolean("speak", true),
            active = o.optBoolean("active", true),
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 3. Семья = связка «родитель ↔ ребёнок» + все настройки,
// которыми родитель управляет детским устройством.
// Идентификатор семьи совпадает с uid родительского аккаунта.
// ═══════════════════════════════════════════════════════════════════════
data class Contact(val name: String = "", val phone: String = "", val emoji: String = "👤") {
    fun toMap() = mapOf("name" to name, "phone" to phone, "emoji" to emoji)
}

data class Family(
    val parentUid: String = "",
    val childUid: String? = null,
    val parentName: String = "",
    val parentPhone: String = "",
    val parentEmail: String = "",
    val childName: String = "",
    val childPhone: String = "",
    val notifySms: Boolean = true,
    val notifyEmail: Boolean = true,
    val missAfterMinutes: Int = 15,   // через сколько минут без ответа считать пропуском
    val snoozeMinutes: Int = 10,      // «напомнить позже» через N минут
    val maxSnoozes: Int = 3,          // сколько раз можно отложить
    val speechRate: Double = 0.85,    // скорость голоса
    val fontScale: Double = 1.3,      // размер шрифта на детском экране
    val exitPin: String = "0000",     // PIN для выхода из детского режима
    val contacts: List<Contact> = emptyList(),
    val childLastSeen: Long = 0L,
    val noAccess: Boolean = false,    // служебный флаг: устройство отвязано
) {
    companion object {
        val NO_ACCESS = Family(noAccess = true)

        fun fromDoc(d: DocumentSnapshot) = Family(
            parentUid = d.getString("parentUid").orEmpty(),
            childUid = d.getString("childUid"),
            parentName = d.getString("parentName").orEmpty(),
            parentPhone = d.getString("parentPhone").orEmpty(),
            parentEmail = d.getString("parentEmail").orEmpty(),
            childName = d.getString("childName").orEmpty(),
            childPhone = d.getString("childPhone").orEmpty(),
            notifySms = d.getBoolean("notifySms") ?: true,
            notifyEmail = d.getBoolean("notifyEmail") ?: true,
            missAfterMinutes = d.getLong("missAfterMinutes")?.toInt() ?: 15,
            snoozeMinutes = d.getLong("snoozeMinutes")?.toInt() ?: 10,
            maxSnoozes = d.getLong("maxSnoozes")?.toInt() ?: 3,
            speechRate = d.getDouble("speechRate") ?: 0.85,
            fontScale = d.getDouble("fontScale") ?: 1.3,
            exitPin = d.getString("exitPin") ?: "0000",
            contacts = (d.get("contacts") as? List<*>)?.mapNotNull { item ->
                (item as? Map<*, *>)?.let {
                    Contact(
                        name = it["name"] as? String ?: "",
                        phone = it["phone"] as? String ?: "",
                        emoji = it["emoji"] as? String ?: "👤",
                    )
                }
            } ?: emptyList(),
            childLastSeen = d.getLong("childLastSeen") ?: 0L,
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 4. Событие по напоминанию (история для родителя).
// Создание события MISSED в облаке запускает SMS и письмо родителю.
// ═══════════════════════════════════════════════════════════════════════
object EventStatus {
    const val CONFIRMED = "CONFIRMED"
    const val SNOOZED = "SNOOZED"
    const val MISSED = "MISSED"
}

data class ReminderEvent(
    val id: String = "",
    val reminderId: String = "",
    val title: String = "",
    val icon: String = "",
    val status: String = "",
    val ts: Long = 0L,
    val snoozeCount: Int = 0,
    val scheduledTime: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "reminderId" to reminderId, "title" to title, "icon" to icon, "status" to status,
        "ts" to ts, "snoozeCount" to snoozeCount, "scheduledTime" to scheduledTime,
    )

    companion object {
        fun fromDoc(d: DocumentSnapshot) = ReminderEvent(
            id = d.id,
            reminderId = d.getString("reminderId").orEmpty(),
            title = d.getString("title").orEmpty(),
            icon = d.getString("icon").orEmpty(),
            status = d.getString("status").orEmpty(),
            ts = d.getLong("ts") ?: 0L,
            snoozeCount = d.getLong("snoozeCount")?.toInt() ?: 0,
            scheduledTime = d.getString("scheduledTime").orEmpty(),
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 5. Сообщение чата. sos=true — кнопка «Мне нужна помощь».
// ═══════════════════════════════════════════════════════════════════════
data class ChatMessage(
    val id: String = "",
    val from: String = "",   // "parent" или "child"
    val text: String = "",
    val ts: Long = 0L,
    val sos: Boolean = false,
) {
    companion object {
        fun fromDoc(d: DocumentSnapshot) = ChatMessage(
            id = d.id,
            from = d.getString("from").orEmpty(),
            text = d.getString("text").orEmpty(),
            ts = d.getLong("ts") ?: 0L,
            sos = d.getBoolean("sos") ?: false,
        )
    }
}
