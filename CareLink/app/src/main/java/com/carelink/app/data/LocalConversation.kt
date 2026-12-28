package com.carelink.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** One conversation per profile, shared only between the two roles on this device. */
class LocalConversation(ctx: Context) {
    private val prefs = LocalProfiles.preferences(ctx, "carelink_messages")

    fun records(): JSONArray = JSONArray(prefs.getString("messages", "[]") ?: "[]")

    val messages = callbackFlow<List<ChatMessage>> {
        fun refresh() {
            val rows = records()
            trySend(List(rows.length()) { i ->
                val row = rows.getJSONObject(i)
                ChatMessage(row.getString("id"), row.getString("from"), row.getString("text"), row.getLong("ts"))
            })
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "messages") refresh()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        refresh()
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    // Only the foreground chat can write. The system persists the file asynchronously.
    fun send(role: Role, text: String) {
        val message = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("from", role.name.lowercase())
            .put("text", text)
            .put("ts", System.currentTimeMillis())
        prefs.edit().putString("messages", records().put(message).toString()).apply()
    }
}
