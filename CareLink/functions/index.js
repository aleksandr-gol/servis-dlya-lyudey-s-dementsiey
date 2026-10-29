/**
 * ═══════════════════════════════════════════════════════════════════════
 * Облачные функции Firebase для приложения «Рядом».
 *  • createPairingCode / redeemPairingCode — сопряжение по одноразовому коду;
 *  • onReminderEvent  — пропуск напоминания → SMS + письмо + push родителю;
 *  • onChatMessage    — сообщения чата → push; SOS → ещё SMS и письмо;
 *  • onReminderChange — родитель изменил напоминания → push "sync" ребёнку.
 * ═══════════════════════════════════════════════════════════════════════
 */
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentWritten } = require("firebase-functions/v2/firestore");
const { defineSecret, defineString } = require("firebase-functions/params");
const { setGlobalOptions } = require("firebase-functions/v2");
const logger = require("firebase-functions/logger");
const admin = require("firebase-admin");
const crypto = require("crypto");
const nodemailer = require("nodemailer");

admin.initializeApp();
const db = admin.firestore();

// Регион должен совпадать с FUNCTIONS_REGION в Repo.kt и подходить к региону Firestore
setGlobalOptions({ region: "europe-west1", maxInstances: 10 });

// ───────────────────────────────────────────────────────────────────────
// БЛОК 1. Параметры и секреты (задаются при деплое, см. README).
// Чтобы отключить SMS или почту — задайте секрету значение "none".
// ───────────────────────────────────────────────────────────────────────
const TWILIO_SID = defineSecret("TWILIO_SID");
const TWILIO_TOKEN = defineSecret("TWILIO_TOKEN");
const SMTP_PASS = defineSecret("SMTP_PASS");
const TWILIO_FROM = defineString("TWILIO_FROM", { default: "" });
const SMTP_USER = defineString("SMTP_USER", { default: "" });
const SMTP_HOST = defineString("SMTP_HOST", { default: "smtp.gmail.com" });
const SMTP_PORT = defineString("SMTP_PORT", { default: "465" });
const SECRETS = [TWILIO_SID, TWILIO_TOKEN, SMTP_PASS];

const CODE_TTL_MS = 10 * 60 * 1000; // код живёт 10 минут
const MAX_ATTEMPTS_PER_HOUR = 10;   // защита от перебора кодов

// ───────────────────────────────────────────────────────────────────────
// БЛОК 2. Создание одноразового кода (вызывает родитель).
// Старые коды семьи удаляются, новый — 6 случайных цифр.
// ───────────────────────────────────────────────────────────────────────
exports.createPairingCode = onCall(async (req) => {
  const auth = req.auth;
  if (!auth || auth.token.firebase?.sign_in_provider === "anonymous") {
    throw new HttpsError("unauthenticated", "Войдите в родительский аккаунт");
  }
  const familyId = auth.uid;
  await db.doc(`families/${familyId}`).set({ parentUid: familyId }, { merge: true });

  const old = await db.collection("pairingCodes").where("familyId", "==", familyId).get();
  const batch = db.batch();
  old.forEach((d) => batch.delete(d.ref));
  await batch.commit();

  let code = null;
  for (let i = 0; i < 10 && !code; i++) {
    const c = crypto.randomInt(0, 1000000).toString().padStart(6, "0");
    const snap = await db.doc(`pairingCodes/${c}`).get();
    if (!snap.exists || snap.data().expiresAt < Date.now()) code = c;
  }
  if (!code) throw new HttpsError("resource-exhausted", "Попробуйте ещё раз");

  const expiresAt = Date.now() + CODE_TTL_MS;
  await db.doc(`pairingCodes/${code}`).set({ familyId, expiresAt, createdAt: Date.now() });
  return { code, expiresAt };
});

// ───────────────────────────────────────────────────────────────────────
// БЛОК 3. Использование кода (вызывает детское устройство).
// В одной транзакции: проверка лимита попыток, срока действия,
// удаление кода (одноразовость) и привязка ребёнка к семье.
// ───────────────────────────────────────────────────────────────────────
exports.redeemPairingCode = onCall(async (req) => {
  if (!req.auth) throw new HttpsError("unauthenticated", "Нет входа");
  const code = String(req.data?.code || "");
  if (!/^\d{6}$/.test(code)) throw new HttpsError("invalid-argument", "Код должен состоять из 6 цифр");

  const uid = req.auth.uid;
  const attemptsRef = db.doc(`pairingAttempts/${uid}`);
  const familyId = await db.runTransaction(async (tx) => {
    const now = Date.now();
    const att = await tx.get(attemptsRef);
    const codeRef = db.doc(`pairingCodes/${code}`);
    const codeSnap = await tx.get(codeRef);

    let { count = 0, windowStart = now } = att.exists ? att.data() : {};
    if (now - windowStart > 3600000) { count = 0; windowStart = now; }
    if (count >= MAX_ATTEMPTS_PER_HOUR) {
      throw new HttpsError("resource-exhausted", "Слишком много попыток. Подождите час.");
    }
    tx.set(attemptsRef, { count: count + 1, windowStart });

    if (!codeSnap.exists || codeSnap.data().expiresAt < now) return null;
    const fid = codeSnap.data().familyId;
    tx.delete(codeRef);
    tx.update(db.doc(`families/${fid}`), {
      childUid: uid,
      childPairedAt: now,
      childLastSeen: now,
      childFcmToken: admin.firestore.FieldValue.delete(),
    });
    return fid;
  });

  if (!familyId) throw new HttpsError("not-found", "Код неверный или устарел. Попросите новый.");
  return { familyId };
});

// ───────────────────────────────────────────────────────────────────────
// БЛОК 4. Каналы доставки: SMS (Twilio), email (SMTP), push (FCM).
// ───────────────────────────────────────────────────────────────────────
function configured(v) { return v && v !== "none"; }

async function sendSms(to, text) {
  const sid = TWILIO_SID.value();
  if (!to || !configured(sid) || !TWILIO_FROM.value()) { logger.info("SMS пропущено: не настроено"); return; }
  const res = await fetch(`https://api.twilio.com/2010-04-01/Accounts/${sid}/Messages.json`, {
    method: "POST",
    headers: {
      Authorization: "Basic " + Buffer.from(`${sid}:${TWILIO_TOKEN.value()}`).toString("base64"),
      "Content-Type": "application/x-www-form-urlencoded",
    },
    body: new URLSearchParams({ To: to, From: TWILIO_FROM.value(), Body: text }),
  });
  if (!res.ok) logger.error("Ошибка SMS", await res.text());
}

async function sendEmail(to, subject, text) {
  const user = SMTP_USER.value();
  const pass = SMTP_PASS.value();
  if (!to || !user || !configured(pass)) { logger.info("Email пропущен: не настроено"); return; }
  const port = Number(SMTP_PORT.value());
  const transport = nodemailer.createTransport({
    host: SMTP_HOST.value(), port, secure: port === 465, auth: { user, pass },
  });
  await transport.sendMail({
    from: `"Рядом" <${user}>`,
    to,
    subject,
    text,
    html: `<div style="font-family:sans-serif;font-size:16px;line-height:1.5">${escapeHtml(text).replace(/\n/g, "<br>")}</div>`,
  });
}

async function push(token, data) {
  if (!token) return;
  try {
    await admin.messaging().send({ token, data, android: { priority: "high" } });
  } catch (e) {
    logger.warn("Push не доставлен", e.message);
  }
}

function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

function fmt(ts, tz) {
  try {
    return new Date(ts).toLocaleString("ru-RU", {
      timeZone: tz || "Europe/Moscow", day: "numeric", month: "long", hour: "2-digit", minute: "2-digit",
    });
  } catch (_) {
    return new Date(ts).toISOString();
  }
}

async function getFamily(fid) {
  return (await db.doc(`families/${fid}`).get()).data() || {};
}

// ───────────────────────────────────────────────────────────────────────
// БЛОК 5. Ответ на напоминание.
// MISSED → SMS + письмо + срочный push; CONFIRMED → тихий push.
// ───────────────────────────────────────────────────────────────────────
exports.onReminderEvent = onDocumentCreated(
  { document: "families/{fid}/events/{eid}", secrets: SECRETS },
  async (event) => {
    const e = event.data?.data();
    if (!e) return;
    const fam = await getFamily(event.params.fid);
    const who = fam.childName || "Подопечный";

    if (e.status === "MISSED") {
      const text =
        `⚠️ ${who} не подтвердил(а) напоминание «${e.title}»\n` +
        `По плану: ${e.scheduledTime}. Отмечено: ${fmt(e.ts, fam.timeZone)}.\n` +
        `Пожалуйста, позвоните и проверьте.`;
      await Promise.all([
        fam.notifySms !== false ? sendSms(fam.parentPhone, text) : null,
        fam.notifyEmail !== false ? sendEmail(fam.parentEmail, `Пропущено напоминание: ${e.title}`, text) : null,
        push(fam.parentFcmToken, { type: "alert", title: "⚠️ Пропущено напоминание", body: `${who}: ${e.title}` }),
      ]);
    } else if (e.status === "CONFIRMED") {
      await push(fam.parentFcmToken, { type: "info", title: `${who}: выполнено ✅`, body: `${e.icon || ""} ${e.title}`.trim() });
    }
  },
);

// ───────────────────────────────────────────────────────────────────────
// БЛОК 6. Сообщения чата.
// От ребёнка → push родителю (SOS — ещё SMS и письмо).
// От родителя → push ребёнку (его телефон зачитает сообщение вслух).
// ───────────────────────────────────────────────────────────────────────
exports.onChatMessage = onDocumentCreated(
  { document: "families/{fid}/messages/{mid}", secrets: SECRETS },
  async (event) => {
    const m = event.data?.data();
    if (!m) return;
    const fam = await getFamily(event.params.fid);
    const who = fam.childName || "Подопечный";

    if (m.from === "child") {
      const tasks = [push(fam.parentFcmToken, { type: m.sos ? "alert" : "message", title: who, body: m.text })];
      if (m.sos) {
        const text = `🆘 ${who} нажал(а) кнопку «Мне нужна помощь» (${fmt(m.ts, fam.timeZone)}). Срочно свяжитесь!`;
        if (fam.notifySms !== false) tasks.push(sendSms(fam.parentPhone, text));
        if (fam.notifyEmail !== false) tasks.push(sendEmail(fam.parentEmail, `🆘 ${who} просит помощи`, text));
      }
      await Promise.all(tasks);
    } else {
      await push(fam.childFcmToken, { type: "message", title: fam.parentName || "Близкий", body: m.text });
    }
  },
);

// ───────────────────────────────────────────────────────────────────────
// БЛОК 7. Изменение напоминаний → детское устройство синхронизируется сразу.
// ───────────────────────────────────────────────────────────────────────
exports.onReminderChange = onDocumentWritten("families/{fid}/reminders/{rid}", async (event) => {
  const fam = await getFamily(event.params.fid);
  await push(fam.childFcmToken, { type: "sync" });
});
