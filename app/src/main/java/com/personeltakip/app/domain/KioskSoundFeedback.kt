package com.personeltakip.app.domain

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import com.personeltakip.app.data.model.EventType
import java.util.Locale

object KioskSoundFeedback {

    private var toneGenerator: ToneGenerator? = null
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsTurkishReady: Boolean = false

    fun initTts(context: Context) {
        if (tts != null) return
        runCatching {
            val appCtx = context.applicationContext
            var engine: TextToSpeech? = null
            engine = TextToSpeech(appCtx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val res = engine?.setLanguage(Locale("tr", "TR"))
                    ttsTurkishReady = res != TextToSpeech.LANG_MISSING_DATA &&
                        res != TextToSpeech.LANG_NOT_SUPPORTED
                    engine?.setSpeechRate(1.02f)
                } else {
                    ttsTurkishReady = false
                }
            }
            tts = engine
        }
    }

    fun isTurkishTtsAvailable(): Boolean = ttsTurkishReady

    private fun getToneGenerator(): ToneGenerator? {
        if (toneGenerator == null) {
            toneGenerator = runCatching {
                ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            }.getOrNull()
        }
        return toneGenerator
    }

    fun playSuccess() {
        runCatching {
            getToneGenerator()?.startTone(ToneGenerator.TONE_PROP_ACK, 160)
        }
    }

    fun playError() {
        runCatching {
            getToneGenerator()?.startTone(ToneGenerator.TONE_PROP_NACK, 240)
        }
    }

    fun speakGreetingOrBeep(
        context: Context,
        ttsEnabled: Boolean,
        fullName: String,
        eventType: EventType
    ) {
        playSuccess()
        if (!ttsEnabled) return
        if (tts == null) initTts(context)
        if (!ttsTurkishReady) return

        val firstName = fullName.trim().split(" ").firstOrNull().orEmpty()
        val phrase = when (eventType) {
            EventType.IN -> "Hoş geldiniz $firstName"
            EventType.OUT -> "İyi akşamlar $firstName"
            EventType.BREAK_START -> "İyi molalar $firstName"
            EventType.BREAK_END -> "Mola dönüşü kaydedildi $firstName"
            EventType.TASK_OUT -> "Görev çıkışı kaydedildi $firstName"
            EventType.TASK_IN -> "Görev dönüşü kaydedildi $firstName"
        }
        runCatching {
            tts?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "pdks_greeting_${System.currentTimeMillis()}")
        }
    }
}
