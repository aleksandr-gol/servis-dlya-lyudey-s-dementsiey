package com.carelink.app.tts

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.carelink.app.data.Prefs
import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Обёртка над системным синтезом речи (TextToSpeech).
// • русский голос, скорость берётся из настроек родителя;
// • текст, отправленный до инициализации движка, ставится в очередь;
// • alarmStream=true — говорить через канал будильника (громко,
//   даже если звук мультимедиа выключен).
// ═══════════════════════════════════════════════════════════════════════
class Speaker(
    context: Context,
    private val alarmStream: Boolean = false,
    private val onFinished: (() -> Unit)? = null,
) : TextToSpeech.OnInitListener {

    private var rate: Float = Prefs(context).speechRate
    @Volatile private var ready = false
    private var queued: String? = null
    private var closed = false
    private val tts = TextToSpeech(context.applicationContext, this) // создаётся последним

    @Synchronized override fun onInit(status: Int) {
        if (closed) return
        if (status != TextToSpeech.SUCCESS) { onFinished?.invoke(); return }
        val ru = Locale("ru", "RU")
        if (tts.isLanguageAvailable(ru) >= TextToSpeech.LANG_AVAILABLE) tts.language = ru
        if (alarmStream) {
            tts.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { onFinished?.invoke() }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { onFinished?.invoke() }
        })
        ready = true
        queued?.let(::say)
        queued = null
    }

    /** Произнести текст. rate — необязательная скорость (для «проверить голос»). */
    @Synchronized fun speak(text: String, rate: Float? = null) {
        if (rate != null) this.rate = rate
        if (closed) return
        if (ready) say(text) else queued = text
    }

    private fun say(text: String) {
        tts.setSpeechRate(rate)
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID) == TextToSpeech.ERROR) onFinished?.invoke()
    }

    @Synchronized fun stop() { queued = null; tts.stop() }
    @Synchronized fun shutdown() { closed = true; stop(); tts.shutdown() }

    private companion object { const val UTTERANCE_ID = "carelink_utt" }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. Speaker для экранов Compose — освобождается при уходе с экрана.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun rememberSpeaker(): Speaker {
    val ctx = LocalContext.current
    val speaker = remember { Speaker(ctx) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }
    return speaker
}
