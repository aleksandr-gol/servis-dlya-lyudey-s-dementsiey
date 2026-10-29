package com.carelink.app.util

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Звонки и SMS прямо из приложения.
// Если разрешение CALL_PHONE выдано — звонок начинается сразу одним
// нажатием (важно для людей с деменцией), иначе открывается номеронабиратель.
// ═══════════════════════════════════════════════════════════════════════
object Comm {
    private fun clean(phone: String) = phone.filter { it.isDigit() || it == '+' }

    fun call(ctx: Context, phone: String) {
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        start(ctx, Intent(if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:${clean(phone)}")))
    }

    fun sms(ctx: Context, phone: String, body: String = "") =
        start(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${clean(phone)}")).putExtra("sms_body", body))

    private fun start(ctx: Context, i: Intent) {
        try {
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "На телефоне нет приложения для этого действия", Toast.LENGTH_LONG).show()
        } catch (e: SecurityException) {
            Toast.makeText(ctx, "Нет разрешения", Toast.LENGTH_LONG).show()
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. Форматирование дат и дней недели на русском.
// ═══════════════════════════════════════════════════════════════════════
private val RU = Locale("ru")
const val DAY_MS = 86_400_000L
val DAY_NAMES = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

fun fmtTime(ts: Long): String = SimpleDateFormat("HH:mm", RU).format(Date(ts))
fun fmtDate(ts: Long): String = SimpleDateFormat("d MMMM", RU).format(Date(ts))
fun fmtDateTime(ts: Long): String = SimpleDateFormat("d MMM, HH:mm", RU).format(Date(ts))
fun fmtLongDate(ts: Long): String =
    SimpleDateFormat("EEEE, d MMMM", RU).format(Date(ts)).replaceFirstChar { it.uppercase() }

fun startOfDay(ts: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
    timeInMillis = ts
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** День недели: 1 = понедельник … 7 = воскресенье */
fun dayOfWeek(ts: Long): Int =
    (Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1

fun hourOf(ts: Long): Int = Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.HOUR_OF_DAY)
