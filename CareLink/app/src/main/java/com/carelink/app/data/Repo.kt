package com.carelink.app.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.TimeZone

// ═══════════════════════════════════════════════════════════════════════
// Репозиторий — единственная точка работы с Firebase.
// Структура базы:
//   families/{familyId}                 — настройки семьи (familyId = uid родителя)
//   families/{familyId}/reminders/{id}  — напоминания (пишет только родитель)
//   families/{familyId}/events/{id}     — история подтверждений (пишет ребёнок)
//   families/{familyId}/messages/{id}   — чат
//   pairingCodes/{code}                 — одноразовые коды (доступ только у функций)
// ═══════════════════════════════════════════════════════════════════════
object Repo {
    val localMode: Boolean get() = !com.carelink.app.CareApp.firebaseReady

    private const val TAG = "Repo"
    /** Регион облачных функций — должен совпадать с functions/index.js */
    private const val FUNCTIONS_REGION = "europe-west1"

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private val functions: FirebaseFunctions get() = FirebaseFunctions.getInstance(FUNCTIONS_REGION)
    val uid: String? get() = if (localMode) LocalStore.FAMILY_ID else auth.currentUser?.uid

    private fun family(fid: String) = db.collection("families").document(fid)

    // ─────────────────────────────────────────────────────────────────
    // БЛОК A. Родительский аккаунт: регистрация и вход по email/паролю.
    // При первом входе создаётся документ семьи.
    // ─────────────────────────────────────────────────────────────────
    suspend fun registerParent(email: String, password: String, name: String): String {
        val uid = auth.createUserWithEmailAndPassword(email.trim(), password).await().user!!.uid
        family(uid).set(
            mapOf(
                "parentUid" to uid, "parentName" to name.trim(), "parentEmail" to email.trim(),
                "timeZone" to TimeZone.getDefault().id,
            ),
            SetOptions.merge(),
        ).await()
        return uid
    }

    suspend fun loginParent(email: String, password: String): String {
        val uid = auth.signInWithEmailAndPassword(email.trim(), password).await().user!!.uid
        family(uid).set(
            mapOf("parentUid" to uid, "timeZone" to TimeZone.getDefault().id),
            SetOptions.merge(),
        ).await()
        return uid
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК B. Сопряжение по одноразовому коду.
    // Родитель получает 6-значный код (живёт 10 минут, сгорает после
    // использования). Детское устройство входит анонимно и «гасит» код —
    // сервер записывает его uid в семью. Вся проверка — в облачной функции,
    // поэтому код нельзя подсмотреть или использовать дважды.
    // ─────────────────────────────────────────────────────────────────
    suspend fun createPairingCode(): Pair<String, Long> {
        check(!localMode) { "Сопряжение недоступно без сервера" }
        val data = functions.getHttpsCallable("createPairingCode").call().await().data as Map<*, *>
        return (data["code"] as String) to (data["expiresAt"] as Number).toLong()
    }

    suspend fun redeemPairingCode(code: String): String {
        check(!localMode) { "Сопряжение недоступно без сервера" }
        // На детском устройстве нужен отдельный анонимный аккаунт
        if (auth.currentUser?.isAnonymous != true) {
            auth.signOut()
            auth.signInAnonymously().await()
        }
        val data = functions.getHttpsCallable("redeemPairingCode")
            .call(mapOf("code" to code)).await().data as Map<*, *>
        return data["familyId"] as String
    }

    fun unpairChild(fid: String) {
        if (localMode) return
        family(fid).update("childUid", FieldValue.delete())
            .addOnFailureListener { Log.w(TAG, "unpair", it) }
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК C. Живые потоки данных (обновляются мгновенно у обоих).
    // ─────────────────────────────────────────────────────────────────
    fun familyFlow(fid: String): Flow<Family?> = if (localMode) LocalStore.family else callbackFlow {
        val reg = family(fid).addSnapshotListener { s, e ->
            when {
                e?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(Family.NO_ACCESS)
                s != null && s.exists() -> trySend(Family.fromDoc(s))
            }
        }
        awaitClose { reg.remove() }
    }

    fun remindersFlow(fid: String): Flow<List<Reminder>> = if (localMode) LocalStore.reminders else callbackFlow {
        val reg = family(fid).collection("reminders").addSnapshotListener { s, _ ->
            s?.let { snap ->
                trySend(snap.documents.map { Reminder.fromDoc(it) }.sortedWith(compareBy({ it.hour }, { it.minute })))
            }
        }
        awaitClose { reg.remove() }
    }

    fun eventsFlow(fid: String): Flow<List<ReminderEvent>> = if (localMode) LocalStore.events else callbackFlow {
        val reg = family(fid).collection("events")
            .orderBy("ts", Query.Direction.DESCENDING).limit(200)
            .addSnapshotListener { s, _ -> s?.let { trySend(it.documents.map { d -> ReminderEvent.fromDoc(d) }) } }
        awaitClose { reg.remove() }
    }

    fun messagesFlow(fid: String): Flow<List<ChatMessage>> = if (localMode) kotlinx.coroutines.flow.flowOf(emptyList()) else callbackFlow {
        val reg = family(fid).collection("messages")
            .orderBy("ts").limitToLast(200)
            .addSnapshotListener { s, _ -> s?.let { trySend(it.documents.map { d -> ChatMessage.fromDoc(d) }) } }
        awaitClose { reg.remove() }
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК D. Запись данных. Firestore сначала пишет локально,
    // поэтому всё работает и без сети — отправится при появлении связи.
    // ─────────────────────────────────────────────────────────────────
    fun updateFamily(fid: String, fields: Map<String, Any?>) {
        if (localMode) { LocalStore.updateFamily(fields); return }
        family(fid).update(fields).addOnFailureListener { Log.w(TAG, "updateFamily", it) }
    }

    fun saveReminder(fid: String, r: Reminder) {
        if (localMode) { LocalStore.saveReminder(r); return }
        val col = family(fid).collection("reminders")
        val ref = if (r.id.isBlank()) col.document() else col.document(r.id)
        ref.set(r.toMap()).addOnFailureListener { Log.w(TAG, "saveReminder", it) }
    }

    fun deleteReminder(fid: String, id: String) {
        if (localMode) { LocalStore.deleteReminder(id); return }
        family(fid).collection("reminders").document(id).delete()
    }

    fun logEvent(fid: String, e: ReminderEvent) {
        if (localMode) { LocalStore.logEvent(e); return }
        family(fid).collection("events").add(e.toMap()).addOnFailureListener { Log.w(TAG, "logEvent", it) }
    }

    fun sendMessage(fid: String, from: Role, text: String, sos: Boolean = false) {
        check(!localMode) { "Для доставки сообщений нужен сервер" }
        family(fid).collection("messages").add(
            mapOf("from" to from.name.lowercase(), "text" to text, "ts" to System.currentTimeMillis(), "sos" to sos),
        )
    }

    fun touchChild(fid: String) { if (!localMode) updateFamily(fid, mapOf("childLastSeen" to System.currentTimeMillis())) }

    suspend fun saveFcmToken(fid: String, role: Role) {
        if (localMode) return
        val token = FirebaseMessaging.getInstance().token.await()
        val field = if (role == Role.CHILD) "childFcmToken" else "parentFcmToken"
        updateFamily(fid, mapOf(field to token))
    }

    // ── Разовое чтение для фоновой синхронизации ──
    suspend fun fetchFamily(fid: String): Family? =
        if (localMode) LocalStore.family.value else family(fid).get().await().takeIf { it.exists() }?.let { Family.fromDoc(it) }

    suspend fun fetchReminders(fid: String): List<Reminder> =
        if (localMode) LocalStore.reminders.value else family(fid).collection("reminders").get().await().documents.map { Reminder.fromDoc(it) }

    fun signOut() { if (!localMode) auth.signOut() }
}
