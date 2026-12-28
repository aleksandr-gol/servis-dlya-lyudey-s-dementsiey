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
import com.carelink.app.R
import com.carelink.app.ui.common.CareIcon
import androidx.compose.ui.unit.dp
import com.carelink.app.data.*
import com.carelink.app.ui.parent.ParentHome
import com.carelink.app.ui.common.NatureHeading
import com.carelink.app.ui.child.ChildHome
import com.carelink.app.ui.child.PinDialog

/** БЛОК: выбор режима на одном устройстве, без входа и сопряжения. */
@Composable
fun LocalRoot() {
    val id by LocalStore.profileId.collectAsState()
    key(id) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        LocalSession(remember(id) { Prefs(ctx) })
    }
}

@Composable
private fun LocalSession(prefs: Prefs) {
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Рядом", style = MaterialTheme.typography.displaySmall)
                    Text("МАЛЕНЬКИЕ ДЕЛА. БОЛЬШАЯ ЗАБОТА.", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                NatureHeading("Каждый день", "Спокойнее вам.\nТеплее близким.", "Дела, которые важно помнить. Люди, с которыми хочется быть рядом.")
                Text("С чего начнём?", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                var unlock by remember { mutableStateOf(false) }
                ModeCard("Для близких", "Настроить напоминания и контакты", true) { unlock = true }
                if (unlock) {
                    PinDialog(
                        expected = requireNotNull(LocalStore.family.value).exitPin,
                        onDismiss = { unlock = false },
                        onSwitch = { unlock = false; choose(Role.PARENT) },
                        onUnpair = {}
                    )
                }
                ModeCard("Для себя", "Посмотреть дела и позвонить близким", false) { choose(Role.CHILD) }
                ProfileSettings()
                Text("Данные хранятся на этом устройстве. Начальный PIN основного профиля — 0000.", style = MaterialTheme.typography.bodySmall,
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
            CareIcon(if (primary) R.drawable.ic_lucide_heart else R.drawable.ic_lucide_user, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Text("→", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleLarge)
        }
    }
}
