package com.carelink.app.ui.parent

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.carelink.app.R
import com.carelink.app.ui.common.CareIcon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carelink.app.data.Contact
import com.carelink.app.data.Family
import com.carelink.app.data.Prefs
import com.carelink.app.data.Repo
import com.carelink.app.tts.rememberSpeaker
import com.carelink.app.ui.common.Field
import com.carelink.app.ui.common.LabeledSlider
import com.carelink.app.ui.common.SectionCard
import com.carelink.app.ui.common.SwitchRow
import com.carelink.app.ui.theme.CareColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.TimeZone
import kotlin.math.roundToInt

// ═══════════════════════════════════════════════════════════════════════
// Вкладка «Настройки» — контроль над детским устройством.
// Изменения копятся локально и отправляются кнопкой «Сохранить»;
// детское устройство получает их мгновенно.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun SettingsTab(fid: String, family: Family?, prefs: Prefs, onLogout: () -> Unit) {
    if (family == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val ctx = LocalContext.current
    val speaker = rememberSpeaker()
    var f by remember(family.parentUid) { mutableStateOf(family) }
    val pinInvalid = f.exitPin != family.exitPin && f.exitPin.length !in 4..6
    var contacts by remember(family.parentUid) { mutableStateOf(family.contacts) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ── БЛОК 1. Сопряжение по одноразовому коду ──
        if (Repo.localMode) {
            com.carelink.app.ui.ProfileSettings()
            LocalExport()
        }
        if (Repo.localMode) SectionCard("Режим одного телефона") {
            Text("Напоминания и настройки сохраняются здесь. Сопряжение с другим телефоном недоступно.")
            Text("Переход к подопечному — кнопкой вверху экрана. Обратно — «Для близких» с вводом PIN текущего профиля.")
        } else PairingSection(fid, family)

        if (Repo.localMode) SectionCard("Демонстрационные данные") {
            Text("10 примеров дел и история за 7 дней. Примеры не запускают уведомления. Ваши записи сохранятся при удалении примеров.")
            OutlinedButton(onClick = {
                com.carelink.app.data.LocalStore.addExamples()
                Toast.makeText(ctx, "Примеры добавлены", Toast.LENGTH_SHORT).show()
            }) { Text("Обновить примеры") }
            OutlinedButton(onClick = {
                com.carelink.app.data.LocalStore.clearExampleStatistics()
                Toast.makeText(ctx, "Статистика примеров очищена, задачи сохранены", Toast.LENGTH_SHORT).show()
            }) { Text("Очистить статистику примеров") }
            TextButton(onClick = {
                com.carelink.app.data.LocalStore.removeExamples()
                Toast.makeText(ctx, "Примеры удалены", Toast.LENGTH_SHORT).show()
            }) { Text("Удалить примеры") }
        }

        // ── БЛОК 2. Данные подопечного ──
        SectionCard("👤 Подопечный") {
            Field("Имя (так к нему обращается голос)", f.childName) { f = f.copy(childName = it) }
            Field("Телефон подопечного", f.childPhone, KeyboardType.Phone) { f = f.copy(childPhone = it) }
        }

        // ── БЛОК 3. Оповещения родителя: SMS и email ──
        SectionCard(if (Repo.localMode) "📞 Контакт близкого" else "📣 Куда сообщать о пропусках и SOS") {
            Field("Ваше имя", f.parentName) { f = f.copy(parentName = it) }
            Field("Ваш телефон (SMS и кнопка звонка)", f.parentPhone, KeyboardType.Phone) { f = f.copy(parentPhone = it) }
            if (!Repo.localMode) {
            Field("Email для писем", f.parentEmail, KeyboardType.Email) { f = f.copy(parentEmail = it) }
            SwitchRow("SMS при пропуске и SOS", f.notifySms) { f = f.copy(notifySms = it) }
            SwitchRow("Письмо на почту", f.notifyEmail) { f = f.copy(notifyEmail = it) }
            } else {
                Text("Кнопка помощи открывает звонок на ваш номер. Автоматическая отправка SMS и писем отключена.")
            }
            LabeledSlider("Считать пропущенным через", f.missAfterMinutes.toFloat(), 5f..60f, 10,
                { "${it.roundToInt()} мин" }) { f = f.copy(missAfterMinutes = it.roundToInt()) }
        }

        // ── БЛОК 4. Правила подтверждения «позже» ──
        SectionCard("⏰ Подтверждение") {
            LabeledSlider("«Напомнить позже» через", f.snoozeMinutes.toFloat(), 5f..30f, 4,
                { "${it.roundToInt()} мин" }) { f = f.copy(snoozeMinutes = it.roundToInt()) }
            LabeledSlider("Сколько раз можно отложить", f.maxSnoozes.toFloat(), 0f..5f, 4,
                { "${it.roundToInt()}" }) { f = f.copy(maxSnoozes = it.roundToInt()) }
        }

        // ── БЛОК 5. Вид и голос детского экрана ──
        SectionCard("Экран подопечного") {
            LabeledSlider("Скорость речи", f.speechRate.toFloat(), 0.5f..1.5f, 9,
                { "%.1f×".format(it) }) { f = f.copy(speechRate = (it * 10).roundToInt() / 10.0) }
            OutlinedButton(onClick = {
                val name = f.childName.ifBlank { "Мама" }
                speaker.speak("$name, напоминание. Пора выпить таблетки.", f.speechRate.toFloat())
            }) { Text("Проверить голос") }
            LabeledSlider("Размер текста", f.fontScale.toFloat(), 1.0f..1.8f, 7,
                { "${(it * 100).roundToInt()}%" }) { f = f.copy(fontScale = (it * 10).roundToInt() / 10.0) }
            OutlinedTextField(
                value = f.exitPin,
                onValueChange = { f = f.copy(exitPin = it.filter(Char::isDigit).take(6)) },
                label = { Text("PIN для близких") },
                supportingText = { Text("От 4 до 6 цифр") },
                singleLine = true,
                isError = pinInvalid,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // ── БЛОК 6. Кнопки звонка на детском экране ──
        SectionCard("📞 Кому может позвонить подопечный") {
            Text("Ваш номер добавляется автоматически.", style = MaterialTheme.typography.bodySmall)
            contacts.forEachIndexed { i, c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CareIcon(R.drawable.ic_lucide_user, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name)
                        Text(c.phone, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { contacts = contacts.filterIndexed { j, _ -> j != i } }) {
                        CareIcon(R.drawable.ic_lucide_trash, "Удалить")
                    }
                }
            }
            AddContact { contacts = contacts + it }
        }

        // ── БЛОК 7. Сохранение и выход ──
        Button(
            enabled = !pinInvalid,
            onClick = {
                Repo.updateFamily(
                    fid,
                    mapOf(
                        "childName" to f.childName.trim(), "childPhone" to f.childPhone.trim(),
                        "parentName" to f.parentName.trim(), "parentPhone" to f.parentPhone.trim(),
                        "parentEmail" to f.parentEmail.trim(),
                        "notifySms" to f.notifySms, "notifyEmail" to f.notifyEmail,
                        "missAfterMinutes" to f.missAfterMinutes, "snoozeMinutes" to f.snoozeMinutes,
                        "maxSnoozes" to f.maxSnoozes, "speechRate" to f.speechRate, "fontScale" to f.fontScale,
                        "exitPin" to f.exitPin.ifBlank { "0000" },
                        "contacts" to contacts.map { it.toMap() },
                        "timeZone" to TimeZone.getDefault().id,
                    ),
                )
                Toast.makeText(ctx, if (Repo.localMode) "Настройки сохранены на телефоне" else "Сохранено — детское устройство обновится само", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("💾 Сохранить настройки", fontSize = 18.sp) }

        OutlinedButton(
            onClick = { if (Repo.localMode) prefs.role = null else { Repo.signOut(); prefs.clear() }; onLogout() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (Repo.localMode) "Выбрать режим" else "Выйти из аккаунта") }
        Spacer(Modifier.height(24.dp))
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 8. Сопряжение: получить одноразовый код (живёт 10 минут, обратный
// отсчёт на экране), статус подключения, отвязка устройства.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun PairingSection(fid: String, family: Family) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf<Pair<String, Long>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmUnpair by remember { mutableStateOf(false) }

    LaunchedEffect(code) {
        val c = code ?: return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            if (now >= c.second) { code = null; break }
            delay(1000)
        }
    }
    // Ребёнок подключился → код больше не нужен
    LaunchedEffect(family.childUid) { if (family.childUid != null) code = null }

    SectionCard("🔗 Сопряжение с детским устройством") {
        if (family.childUid != null) {
            Text("✅ Детское устройство подключено", color = CareColors.Done, fontWeight = FontWeight.Bold)
            Text("Можно подключить новое — старое отключится автоматически.", style = MaterialTheme.typography.bodySmall)
        } else {
            Text("На телефоне подопечного установите приложение, выберите «Детский аккаунт» и введите код.")
        }
        code?.let { c ->
            Text(c.first.chunked(3).joinToString(" "), fontSize = 44.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp, color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            val left = ((c.second - now) / 1000).coerceAtLeast(0)
            Text("Код одноразовый, действует ещё %d:%02d".format(left / 60, left % 60),
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !loading,
                onClick = {
                    loading = true; error = null
                    scope.launch {
                        try { code = Repo.createPairingCode() }
                        catch (e: Exception) { error = e.localizedMessage ?: "Не удалось получить код" }
                        finally { loading = false }
                    }
                },
            ) { Text(if (code == null) "Получить код" else "Новый код") }
            if (family.childUid != null) {
                OutlinedButton(onClick = { confirmUnpair = true }) { Text("Отвязать") }
            }
        }
    }

    if (confirmUnpair) {
        AlertDialog(
            onDismissRequest = { confirmUnpair = false },
            title = { Text("Отвязать детское устройство?") },
            text = { Text("Оно перестанет получать напоминания, пока вы не подключите его снова по новому коду.") },
            confirmButton = { TextButton(onClick = { Repo.unpairChild(fid); confirmUnpair = false }) { Text("Отвязать") } },
            dismissButton = { TextButton(onClick = { confirmUnpair = false }) { Text("Отмена") } },
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 9. Добавление контакта для кнопки звонка.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun AddContact(onAdd: (Contact) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("👩") }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        listOf("👩", "👨", "👧", "👦", "👵", "👴", "🩺", "🏥", "👤").forEach { e ->
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .background(if (emoji == e) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { emoji = e },
                contentAlignment = Alignment.Center,
            ) { Text(e, fontSize = 22.sp) }
        }
    }
    Field("Имя (например, «Дочь Аня»)", name) { name = it }
    Field("Телефон", phone, KeyboardType.Phone) { phone = it }
    OutlinedButton(
        enabled = name.isNotBlank() && phone.isNotBlank(),
        onClick = { onAdd(Contact(name.trim(), phone.trim(), emoji)); name = ""; phone = "" },
    ) { Text("+ Добавить контакт") }
}
