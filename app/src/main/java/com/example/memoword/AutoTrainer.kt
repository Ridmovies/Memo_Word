package com.example.memoword

import android.os.Handler
import android.os.Looper

class AutoTrainer(
    private val voice: VoiceHelper,
    private val onShowCard: (WordItem) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    var isRunning = false
        private set

    fun start(
        queue: MutableList<WordItem>,
        allWords: List<WordItem>,
        delayAfterEngSec: Double,
        delayAfterRusSec: Double,
        speakEng: Boolean,
        speakRus: Boolean,
        isRandom: Boolean
    ) {
        stop()
        val engPauseMillis = (delayAfterEngSec * 1000).toLong().coerceAtLeast(0L)
        val rusPauseMillis = (delayAfterRusSec * 1000).toLong().coerceAtLeast(300L)
        isRunning = true

        fun playNextWord() {
            if (!isRunning) return
            if (queue.isEmpty()) {
                queue.addAll(if (isRandom) allWords.shuffled() else allWords)
            }

            val current = queue.removeAt(0)

            handler.post {
                if (isRunning) onShowCard(current)
            }

            val scheduleNext = {
                if (isRunning) {
                    handler.postDelayed({ playNextWord() }, rusPauseMillis)
                }
            }

            val speakTranslation = {
                if (!isRunning) {
                    // Остановлено
                } else if (speakRus) {
                    voice.speakRussian(current.russian) {
                        scheduleNext()
                    }
                } else {
                    scheduleNext()
                }
            }

            if (speakEng) {
                voice.speak(current.english) {
                    if (isRunning) {
                        handler.postDelayed({ speakTranslation() }, engPauseMillis)
                    }
                }
            } else {
                handler.postDelayed({ speakTranslation() }, engPauseMillis)
            }
        }

        playNextWord()
    }

    fun stop() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        voice.stopSpeech()
    }
}
