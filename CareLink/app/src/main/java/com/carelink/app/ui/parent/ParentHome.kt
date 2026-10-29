@file:OptIn(ExperimentalMaterial3Api::class)

package com.carelink.app.ui.parent

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.carelink.app.R
import com.carelink.app.ui.common.CareIcon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.carelink.app.data.Family
import com.carelink.app.data.Prefs
import com.carelink.app.data.Repo
import com.carelink.app.data.Role
import com.carelink.app.ui.chat.ChatScreen
import com.carelink.app.util.Comm
import com.carelink.app.util.fmtDateTime

// ═══════════════════════════════════════════════════════════════════════
// Родительская панель — полный функционал и контроль над детским устройством.
// БЛОК 1: шапка со статусом подопечного («на связи» / «был в сети …»)
//         и кнопкой звонка.
// БЛОК 2: нижние вкладки — Напоминания, История, Чат, Настройки.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun ParentHome(fid: String, prefs: Prefs, onOpenChild: (() -> Unit)? = null, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val family by remember(fid) { Repo.familyFlow(fid) }.collectAsState(initial = null)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(family) { family?.let { prefs.saveFamily(it) } }

    val tabs = listOf(R.drawable.ic_lucide_calendar_days to "Дела", R.drawable.ic_lucide_list_checks to "История", R.drawable.ic_lucide_phone to if (Repo.localMode) "Связь" else "Чат", R.drawable.ic_lucide_settings to "Настройки")

    Scaffold(
        // ── БЛОК 1. Шапка ──
        topBar = {
            Column {
            TopAppBar(
                title = {
                    Column {
                        Text(family?.childName?.takeIf { it.isNotBlank() } ?: "Мой близкий", style = MaterialTheme.typography.titleLarge)
                        Text(if (Repo.localMode) "Рядом · забота каждый день" else statusLine(family), style = MaterialTheme.typography.bodySmall)
                    }
                },
                actions = {
                    val phone = family?.childPhone.orEmpty()
                    if (phone.isNotBlank()) {
                        IconButton(onClick = { Comm.call(ctx, phone) }) { CareIcon(R.drawable.ic_lucide_phone, "Позвонить") }
                    }
                },
            )
            onOpenChild?.let { open ->
                FilledTonalButton(
                    onClick = open,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).heightIn(min = 48.dp),
                ) { Text("Перейти на экран близкого  →") }
            }
            }
        },
        // ── БЛОК 2. Вкладки ──
        bottomBar = {
            NavigationBar(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(24.dp)), containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                tabs.forEachIndexed { i, (symbol, title) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { CareIcon(symbol) },
                        label = { Text(title, maxLines = 1) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> RemindersTab(fid)
                1 -> HistoryTab(fid)
                2 -> ChatScreen(fid, Role.PARENT, family)
                else -> SettingsTab(fid, family, prefs, onLogout)
            }
        }
    }
}

fun statusLine(f: Family?): String = when {
    f == null -> "Загрузка…"
    f.childUid == null -> "🔌 Детское устройство не подключено"
    System.currentTimeMillis() - f.childLastSeen < 30 * 60_000 -> "🟢 На связи"
    f.childLastSeen > 0 -> "⚪ Был(а) в сети ${fmtDateTime(f.childLastSeen)}"
    else -> "⚪ Ещё не выходил(а) на связь"
}
