package com.carelink.app.ui.alert

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.carelink.app.R
import com.carelink.app.ui.common.CareIcon
import com.carelink.app.ui.common.ReminderSymbol
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carelink.app.data.Prefs
import com.carelink.app.data.Reminder
import com.carelink.app.reminder.ReminderFlow
import com.carelink.app.reminder.ReminderScheduler
import com.carelink.app.tts.SpeakService
import com.carelink.app.ui.theme.CareColors
import com.carelink.app.ui.theme.CareTheme

// ═══════════════════════════════════════════════════════════════════════
// Полноэкранное окно напоминания — появляется поверх экрана блокировки
// и включает экран. Три огромные кнопки:
//   ✅ СДЕЛАНО — подтвердить сейчас;
//   ⏰ Напомнить через N минут — подтвердить позже (лимит задаёт родитель);
//   🔊 Прочитать ещё раз — повторить озвучивание.
// ═══════════════════════════════════════════════════════════════════════
class ReminderAlertActivity : ComponentActivity() {

    // ── БЛОК 1. Показ поверх блокировки ──
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    // ── БЛОК 2. Данные берутся из локального кэша — интернет не нужен ──
    private fun render(i: Intent) {
        val id = i.getStringExtra(ReminderScheduler.EXTRA_ID) ?: return finish()
        val p = Prefs(this)
        val r = p.reminders.firstOrNull { it.id == id } ?: return finish()
        val count = p.pendingCount(id) ?: return finish()
        if (p.deadline(id) < 0) return finish()
        setContent {
            key(id, count) {
                LaunchedEffect(Unit) {
                    while (p.pendingCount(id) == count && p.deadline(id) >= 0) {
                        kotlinx.coroutines.delay(500)
                    }
                    finish()
                }
            }
            CareTheme(fontScale = p.fontScale.coerceAtMost(1.4f)) {
                AlertScreen(
                    r = r,
                    pending = true,
                    canSnooze = count < p.maxSnoozes,
                    snoozeMinutes = p.snoozeMinutes,
                    onSpeak = { SpeakService.start(this, ReminderFlow.buildSpeech(r, p)) },
                    onDone = { ReminderFlow.confirm(this, id); finish() },
                    onSnooze = { ReminderFlow.snooze(this, id); finish() },
                    onClose = { finish() },
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 3. Разметка окна напоминания.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun AlertScreen(
    r: Reminder, pending: Boolean, canSnooze: Boolean, snoozeMinutes: Int,
    onSpeak: () -> Unit, onDone: () -> Unit, onSnooze: () -> Unit, onClose: () -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxSize().background(CareColors.AlertBg).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        ReminderSymbol(r.icon, Modifier.size(96.dp))
        Text(r.title, fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 40.sp,
            color = Color(0xFF1B1B1B))
        if (r.text.isNotBlank()) {
            Text(r.text, fontSize = 24.sp, textAlign = TextAlign.Center, lineHeight = 30.sp, color = Color(0xFF333333))
        }
        Spacer(Modifier.height(8.dp))
        if (pending) {
            Button(
                onClick = onDone, modifier = Modifier.fillMaxWidth().height(110.dp), shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = CareColors.Done),
            ) { CareIcon(R.drawable.ic_lucide_check, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("СДЕЛАНО", fontSize = 32.sp, fontWeight = FontWeight.Bold) }
            if (canSnooze) {
                Button(
                    onClick = onSnooze, modifier = Modifier.fillMaxWidth().height(84.dp), shape = shape,
                    colors = ButtonDefaults.buttonColors(containerColor = CareColors.Snooze, contentColor = Color.Black),
                ) { Text("Напомнить через $snoozeMinutes мин", fontSize = 22.sp, textAlign = TextAlign.Center) }
            }
        } else {
            Text("Это напоминание уже отмечено 👍", fontSize = 22.sp, textAlign = TextAlign.Center)
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(72.dp), shape = shape) {
                Text("Закрыть", fontSize = 24.sp)
            }
        }
        OutlinedButton(onClick = onSpeak, modifier = Modifier.fillMaxWidth().height(64.dp), shape = shape) {
            Text("Прочитать ещё раз", fontSize = 22.sp)
        }
    }
}
