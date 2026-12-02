package com.example.memoword

import android.os.Handler
import android.os.Looper

class AutoTrainer(
    private val voice: VoiceHelper,
    private val onShowCard: (WordItem) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var mainRunnable: Runnable? = null
    private var rusRunnable: Runnable? = null
    var isRunning = false
        private set

    fun start(
        queue: MutableList<WordItem>,
        allWords: List<WordItem>,
        intervalSec: Long,
        speakEng: Boolean,
        speakRus: Boolean
    ) {
        stop()
        val delayMillis = if (intervalSec > 0) intervalSec * 1000L else 4000L
        isRunning = true

        mainRunnable = object : Runnable {
            override fun run() {
                if (!isRunning) return
                if (queue.isEmpty()) queue.addAll(allWords.shuffled())

                val current = queue.removeAt(0)
                queue.add(current)
                onShowCard(current)

                if (speakEng) {
                    voice.speak(current.english)
                }

                if (speakRus) {
                    val rusDelay = if (speakEng) delayMillis / 2 else 0L
                    rusRunnable = Runnable {
                        if (isRunning) voice.speakRussian(current.russian)
                    }
                    handler.postDelayed(rusRunnable!!, rusDelay)
                }

                handler.postDelayed(this, delayMillis)
            }
        }
        handler.post(mainRunnable!!)
    }

    fun stop() {
        isRunning = false
        mainRunnable?.let { handler.removeCallbacks(it) }
        rusRunnable?.let { handler.removeCallbacks(it) }
    }
}
