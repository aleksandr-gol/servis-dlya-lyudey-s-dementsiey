package com.carelink.app.ui.common

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Мелкие переиспользуемые элементы форм.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
fun Field(label: String, value: String, type: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type), modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun LabeledSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int,
    format: (Float) -> String, onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f))
            Text(format(value), fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
fun EmptyHint(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. Центр разрешений.
// Показывает только те разрешения, которых не хватает, с кнопкой для
// каждого. Перепроверяется при возвращении на экран.
// Для детского устройства важны: уведомления, точные будильники,
// полноэкранные напоминания, звонки и работа в фоне.
// ═══════════════════════════════════════════════════════════════════════
private sealed interface PermAction {
    data class Runtime(val permission: String) : PermAction
    data class OpenSettings(val intent: Intent) : PermAction
}

private data class PermItem(val title: String, val action: PermAction)

@Composable
fun PermissionCenter(forChild: Boolean) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val items = remember(tick, forChild) { missingPermissions(ctx, forChild) }
    if (items.isEmpty()) return

    var expanded by remember { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Настройка напоминаний", style = MaterialTheme.typography.titleMedium)
                    Text("Разрешений: ${items.size}", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Свернуть" else "Настроить") }
            }
            if (expanded) {
            Text(
                if (forChild) "Попросите близкого нажать эти кнопки — без них напоминания могут не прийти."
                else "Разрешите уведомления, чтобы сразу узнавать о пропусках и сообщениях.",
            )
            items.forEach { item ->
                OutlinedButton(
                    onClick = {
                        when (val a = item.action) {
                            is PermAction.Runtime -> launcher.launch(a.permission)
                            is PermAction.OpenSettings -> openSettings(ctx, a.intent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(item.title) }
            }
            }
        }
    }
}

private fun granted(ctx: Context, p: String) =
    ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

private fun missingPermissions(ctx: Context, forChild: Boolean): List<PermItem> = buildList {
    val pkg = Uri.parse("package:${ctx.packageName}")
    if (Build.VERSION.SDK_INT >= 33 && !granted(ctx, Manifest.permission.POST_NOTIFICATIONS)) {
        add(PermItem("Разрешить уведомления", PermAction.Runtime(Manifest.permission.POST_NOTIFICATIONS)))
    }
    val manager = ctx.getSystemService(NotificationManager::class.java)
    if (Build.VERSION.SDK_INT < 33 && !manager.areNotificationsEnabled()) {
        add(PermItem("Включить уведомления", PermAction.OpenSettings(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))))
    }
    if (!forChild) return@buildList
    val channel = com.carelink.app.reminder.Notifications.CH_REMINDERS
    val importance = manager.getNotificationChannel(channel)?.importance
    if (importance != null && importance < NotificationManager.IMPORTANCE_HIGH) {
        add(PermItem("Включить всплывающие напоминания", PermAction.OpenSettings(
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, channel))))
    }
    if (Build.VERSION.SDK_INT >= 31 && !ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
        add(PermItem("Разрешить точные будильники",
            PermAction.OpenSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))))
    }
    if (Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
        add(PermItem("Показывать напоминания на весь экран",
            PermAction.OpenSettings(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg))))
    }
    if (!granted(ctx, Manifest.permission.CALL_PHONE)) {
        add(PermItem("Звонить одним нажатием", PermAction.Runtime(Manifest.permission.CALL_PHONE)))
    }
    if (!ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)) {
        add(PermItem("Не ограничивать работу в фоне",
            PermAction.OpenSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))))
    }
}

private fun openSettings(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent)
    } catch (e: Exception) {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
    }
}
