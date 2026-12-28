package com.carelink.app.ui.parent

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.carelink.app.data.*
import com.carelink.app.ui.common.SectionCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.TimeZone

/** Explicit allowlist prevents credentials and internal preference keys leaking into exports. */
private fun Family.exportFields() = JSONObject()
    .put("childName", childName).put("childPhone", childPhone)
    .put("parentName", parentName).put("parentPhone", parentPhone)
    .put("contacts", JSONArray(contacts.map { JSONObject(it.toMap()) }))
    .put("missAfterMinutes", missAfterMinutes).put("snoozeMinutes", snoozeMinutes)
    .put("maxSnoozes", maxSnoozes).put("speechRate", speechRate).put("fontScale", fontScale)

@Composable
internal fun LocalExport() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val family = LocalStore.family.value ?: return@rememberLauncherForActivityResult
        val name = LocalProfiles.activeName(context)
        val chat = LocalConversation(context)
        val reminders = LocalStore.reminders.value
        val events = LocalStore.events.value
        writing = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val data = JSONObject()
                        .put("schemaVersion", 1)
                        .put("exportedAtMillis", System.currentTimeMillis())
                        .put("timeZone", TimeZone.getDefault().id)
                        .put("profile", name)
                        .put("family", family.exportFields())
                        .put("reminders", JSONArray(reminders.map { it.toJson() }))
                        .put("events", JSONArray(events.map { JSONObject(it.toMap()).put("id", it.id) }))
                        .put("messages", chat.records())
                    val stream = checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                    stream.bufferedWriter(Charsets.UTF_8).use { it.write(data.toString(2)) }
                }
                Toast.makeText(context, "Данные сохранены", Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(context, "Не удалось записать файл. Выберите другую папку.", Toast.LENGTH_LONG).show()
            } finally {
                writing = false
            }
        }
    }
    SectionCard("Экспорт данных") {
        Text("В файл JSON войдут сохранённые настройки, контакты, дела, история и чат текущего профиля. PIN не включён. Файл не зашифрован.")
        OutlinedButton(
            enabled = !writing,
            onClick = { picker.launch("Ryadom-${LocalDate.now()}.json") },
        ) { Text(if (writing) "Сохранение…" else "Сохранить JSON") }
    }
}
