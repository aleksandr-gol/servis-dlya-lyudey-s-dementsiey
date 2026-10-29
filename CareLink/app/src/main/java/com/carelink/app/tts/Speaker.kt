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
    private val queue = mutableListOf<String>()
    private val tts = TextToSpeech(context.applicationContext, this) // создаётся последним

    override fun onInit(status: Int) {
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
        synchronized(queue) { queue.forEach(::say); queue.clear() }
    }

    /** Произнести текст. rate — необязательная скорость (для «проверить голос»). */
    fun speak(text: String, rate: Float? = null) {
        if (rate != null) this.rate = rate
        if (ready) say(text) else synchronized(queue) { queue += text }
    }

    private fun say(text: String) {
        tts.setSpeechRate(rate)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
    }

    fun stop() { tts.stop() }
    fun shutdown() { tts.stop(); tts.shutdown() }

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
