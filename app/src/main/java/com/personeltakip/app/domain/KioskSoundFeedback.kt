package com.personeltakip.app.domain

import android.media.AudioManager
import android.media.ToneGenerator

object KioskSoundFeedback {
    fun playSuccess() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 160)
        }
    }

    fun playError() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(ToneGenerator.TONE_PROP_NACK, 240)
        }
    }
}
