package com.carelink.app.ui

import androidx.compose.foundation.layout.*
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
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        savedScreens.SaveableStateProvider(role?.name ?: "choose") {
        when (role) {
            Role.PARENT -> ParentHome(LocalStore.FAMILY_ID, prefs, onOpenChild = { choose(Role.CHILD) }) { choose(null) }
            Role.CHILD -> ChildHome(LocalStore.FAMILY_ID, prefs, onOpenParent = { choose(Role.PARENT) }) { choose(null) }
            null -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, androidx.compose.ui.Alignment.CenterVertically),
            ) {
                Text("Рядом", style = MaterialTheme.typography.displaySmall)
                Text("Работает на этом телефоне без регистрации", style = MaterialTheme.typography.titleLarge)
                Text("В режиме для близких создайте напоминания и настройте контакты. Затем откройте простой экран для подопечного. Данные сохраняются на этом телефоне.")
                Button(onClick = { choose(Role.PARENT) }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                    Text("Режим для близких")
                }
                OutlinedButton(onClick = { choose(Role.CHILD) }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                    Text("Режим подопечного")
                }
                Text("Связь между телефонами и автоматические SMS/email пока недоступны.", style = MaterialTheme.typography.bodySmall)
            }
        }
        }
    }
}
