package com.carelink.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carelink.app.data.*
import com.carelink.app.ui.parent.ParentHome
import com.carelink.app.ui.child.ChildHome

/** БЛОК: выбор режима на одном устройстве, без входа и сопряжения. */
@Composable
fun LocalRoot(prefs: Prefs) {
    var role by remember { mutableStateOf(prefs.role) }
    val savedScreens = rememberSaveableStateHolder()
    fun choose(next: Role?) { prefs.role = next; role = next }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        savedScreens.SaveableStateProvider(role?.name ?: "choose") {
        when (role) {
            Role.PARENT -> ParentHome(LocalStore.FAMILY_ID, prefs, onOpenChild = { choose(Role.CHILD) }) { choose(null) }
            Role.CHILD -> ChildHome(LocalStore.FAMILY_ID, prefs, onOpenParent = { choose(Role.PARENT) }) { choose(null) }
            null -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            ) {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(Icons.Default.Favorite, null, Modifier.padding(20.dp).size(36.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Рядом", style = MaterialTheme.typography.displaySmall)
                    Text("Забота в простых вещах", style = MaterialTheme.typography.titleLarge)
                    Text("Напоминания на каждый день и связь с близкими. Выберите, как вы хотите пользоваться приложением.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                ModeCard("Для близких", "Настроить напоминания и контакты", true) { choose(Role.PARENT) }
                ModeCard("Для себя", "Посмотреть дела и позвонить близким", false) { choose(Role.CHILD) }
                Text("Без регистрации · данные на этом устройстве", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        }
    }
}

@Composable
private fun ModeCard(title: String, subtitle: String, primary: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (primary) Icons.Default.Favorite else Icons.Default.Person, null, Modifier.size(26.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Text("→", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleLarge)
        }
    }
}
