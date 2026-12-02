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
        delayAfterFirstSec: Double,
        delayAfterSecondSec: Double,
        speakFirst: Boolean,
        speakSecond: Boolean,
        isRandom: Boolean,
        isReverse: Boolean
    ) {
        stop()
        val firstPauseMillis = (delayAfterFirstSec * 1000).toLong().coerceAtLeast(0L)
        val secondPauseMillis = (delayAfterSecondSec * 1000).toLong().coerceAtLeast(300L)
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

            // Шаг 3: Пауза после перевода перед следующей карточкой
            val scheduleNext = {
                if (isRunning) {
                    handler.postDelayed({ playNextWord() }, secondPauseMillis)
                }
            }

            // Шаг 2: Озвучка перевода (второй фразы)
            val playSecondPhrase = {
                if (!isRunning) {
                    // Остановлено
                } else if (speakSecond) {
                    if (isReverse) {
                        voice.speak(current.english) { scheduleNext() }
                    } else {
                        voice.speakRussian(current.russian) { scheduleNext() }
                    }
                } else {
                    scheduleNext()
                }
            }

            // Шаг 1: Озвучка первой фразы
            if (speakFirst) {
                if (isReverse) {
                    voice.speakRussian(current.russian) {
                        if (isRunning) handler.postDelayed({ playSecondPhrase() }, firstPauseMillis)
                    }
                } else {
                    voice.speak(current.english) {
                        if (isRunning) handler.postDelayed({ playSecondPhrase() }, firstPauseMillis)
                    }
                }
            } else {
                handler.postDelayed({ playSecondPhrase() }, firstPauseMillis)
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
