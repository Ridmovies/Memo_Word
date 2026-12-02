package com.example.memoword

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import java.util.Locale

class VoiceHelper(private val context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context, this)
    private var onSpeechFinished: (() -> Unit)? = null
    private var englishRate: Float = 1.0f

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Toast.makeText(context, "Английский пакет озвучки не установлен", Toast.LENGTH_SHORT).show()
            }

            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    val callback = onSpeechFinished
                    onSpeechFinished = null
                    callback?.invoke()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    val callback = onSpeechFinished
                    onSpeechFinished = null
                    callback?.invoke()
                }
            })
        }
    }

    fun setEnglishRate(rate: Float) {
        englishRate = rate
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        onSpeechFinished = onDone
        tts.language = Locale.US
        tts.setSpeechRate(englishRate) // Применяем выбранную скорость только для ENG
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ENG_ID")
    }

    fun speakRussian(text: String, onDone: (() -> Unit)? = null) {
        onSpeechFinished = onDone
        tts.language = Locale("ru")
        tts.setSpeechRate(1.0f) // Русский всегда звучит в обычном темпе
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "RUS_ID")
    }

    fun stopSpeech() {
        onSpeechFinished = null
        tts.stop()
    }

    fun shutdown() {
        stopSpeech()
        tts.shutdown()
    }
}
