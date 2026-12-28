package com.carelink.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.carelink.app.data.LocalProfiles

@Composable
fun ProfileSettings() {
    val ctx = LocalContext.current
    val current = LocalProfiles.activeId(ctx)
    var show by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { show = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Профили · ${LocalProfiles.activeName(ctx)}")
    }
    if (!show) return
    val profiles = remember { LocalProfiles.names(ctx) }
    var selected by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val editing = creating || selected != null
    AlertDialog(
        onDismissRequest = { show = false },
        title = { Text(when {
            creating -> "Новый профиль"
            selected != null -> selected?.let { profiles[it] }.orEmpty()
            else -> "Профили"
        }) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!editing) {
                    Text("Сейчас открыт профиль «${profiles[current]}». У каждого профиля свои дела, история, сообщения и контакты.")
                    profiles.forEach { (id, label) ->
                        if (id != current) OutlinedButton(
                            onClick = { selected = id }, modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                } else {
                    Text("Напоминания будут приходить только для выбранного профиля. Сохраните изменения в настройках до переключения.")
                    if (creating) {
                        OutlinedTextField(
                            name, { name = it.take(40); error = null },
                            label = { Text("Имя профиля") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(if (creating) "Придумайте PIN из 4–6 цифр. Он также открывает режим для близких."
                         else "Введите PIN для входа в режим для близких.")
                    OutlinedTextField(
                        pin, { pin = it.filter(Char::isDigit).take(6); error = null },
                        label = { Text("PIN") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!editing) creating = true
                else {
                    error = LocalProfiles.open(ctx, selected, name, pin)
                    if (error == null) show = false
                }
            }) { Text(if (!editing) "Создать профиль" else if (creating) "Создать" else "Открыть") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (!editing) show = false
                else {
                    creating = false
                    selected = null
                    name = ""
                    pin = ""
                    error = null
                }
            }) { Text(if (editing) "Назад" else "Закрыть") }
        }
    )
}
