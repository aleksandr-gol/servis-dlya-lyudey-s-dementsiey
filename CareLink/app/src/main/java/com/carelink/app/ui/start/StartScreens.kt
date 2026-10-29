@file:OptIn(ExperimentalMaterial3Api::class)

package com.carelink.app.ui.start

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.carelink.app.ui.common.ReminderSymbol
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carelink.app.data.Repo
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Выбор роли при первом запуске.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun RoleScreen(onParent: () -> Unit, onChild: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Рядом", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        Text("Напоминания и связь для людей с деменцией и их близких",
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(32.dp))
        RoleCard("👨‍👩‍👧", "Родительский аккаунт",
            "Для близких и опекунов: создаёт напоминания, управляет детским устройством, получает SMS и письма о пропусках.",
            onParent)
        Spacer(Modifier.height(16.dp))
        RoleCard("🧓", "Детский аккаунт",
            "Простой экран для человека, которому нужны напоминания. Подключается к родительскому по коду.",
            onChild)
    }
}

@Composable
private fun RoleCard(emoji: String, title: String, desc: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            ReminderSymbol(emoji, Modifier.size(44.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(desc, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. Вход / регистрация родителя (email + пароль).
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun ParentAuthScreen(onBack: () -> Unit, onDone: (String) -> Unit) {
    var register by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Назад") }
        Text(if (register) "Регистрация" else "Вход для близких", style = MaterialTheme.typography.headlineMedium)
        if (register) {
            OutlinedTextField(name, { name = it }, label = { Text("Ваше имя") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(password, { password = it }, label = { Text("Пароль (от 6 символов)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                loading = true; error = null
                scope.launch {
                    try {
                        val uid = if (register) Repo.registerParent(email, password, name) else Repo.loginParent(email, password)
                        onDone(uid)
                    } catch (e: Exception) {
                        error = e.localizedMessage ?: "Не удалось войти"
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading && email.isNotBlank() && password.length >= 6,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text(if (register) "Создать аккаунт" else "Войти", fontSize = 18.sp)
        }
        TextButton(onClick = { register = !register }) {
            Text(if (register) "Уже есть аккаунт? Войти" else "Нет аккаунта? Зарегистрироваться")
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 3. Подключение детского устройства по одноразовому коду.
// Крупное поле на 6 цифр, никаких паролей.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun ChildPairScreen(onBack: () -> Unit, onDone: (String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Назад", fontSize = 18.sp) }
        Text("Подключение", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Введите код из 6 цифр с телефона близкого человека (раздел «Настройки» → «Получить код»).",
            fontSize = 20.sp)
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.filter(Char::isDigit).take(6) },
            placeholder = { Text("000000", fontSize = 40.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
            textStyle = TextStyle(fontSize = 40.sp, letterSpacing = 8.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 18.sp) }
        Button(
            onClick = {
                loading = true; error = null
                scope.launch {
                    try {
                        onDone(Repo.redeemPairingCode(code))
                    } catch (e: Exception) {
                        error = e.localizedMessage ?: "Не получилось подключиться"
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = code.length == 6 && !loading,
            modifier = Modifier.fillMaxWidth().height(72.dp),
        ) {
            if (loading) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
            else Text("Подключить", fontSize = 24.sp)
        }
    }
}
