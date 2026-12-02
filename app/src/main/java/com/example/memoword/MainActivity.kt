package com.example.memoword

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    private lateinit var storage: WordStorage
    private lateinit var voice: VoiceHelper
    private lateinit var translator: TranslatorHelper

    private val allWords = mutableListOf<WordItem>()
    private val trainingQueue = mutableListOf<WordItem>()

    private lateinit var layoutAddScreen: LinearLayout
    private lateinit var layoutTrainScreen: LinearLayout
    private lateinit var layoutDictScreen: LinearLayout
    private lateinit var etEnglishWord: EditText
    private lateinit var etRussianWord: EditText
    private lateinit var etInterval: EditText
    private lateinit var btnAutoTrain: Button
    private lateinit var tvCardEnglish: TextView
    private lateinit var tvCardRussian: TextView
    private lateinit var tvDictCount: TextView
    private lateinit var llDictionaryList: LinearLayout

    private var isAutoTraining = false
    private val autoHandler = Handler(Looper.getMainLooper())
    private var autoRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        storage = WordStorage(this)
        voice = VoiceHelper(this)
        translator = TranslatorHelper()
        allWords.addAll(storage.loadWords())

        val btnTabAdd = findViewById<Button>(R.id.btnTabAdd)
        val btnTabTrain = findViewById<Button>(R.id.btnTabTrain)
        val btnTabDict = findViewById<Button>(R.id.btnTabDict)

        layoutAddScreen = findViewById(R.id.layoutAddScreen)
        layoutTrainScreen = findViewById(R.id.layoutTrainScreen)
        layoutDictScreen = findViewById(R.id.layoutDictScreen)

        etEnglishWord = findViewById(R.id.etEnglishWord)
        etRussianWord = findViewById(R.id.etRussianWord)
        val btnTranslate = findViewById<Button>(R.id.btnTranslate)
        val btnSpeakInput = findViewById<Button>(R.id.btnSpeakInput)
        val btnSaveWord = findViewById<Button>(R.id.btnSaveWord)

        etInterval = findViewById(R.id.etInterval)
        btnAutoTrain = findViewById(R.id.btnAutoTrain)
        tvCardEnglish = findViewById(R.id.tvCardEnglish)
        tvCardRussian = findViewById(R.id.tvCardRussian)
        val btnSpeakCard = findViewById<Button>(R.id.btnSpeakCard)
        val btnShowTranslation = findViewById<Button>(R.id.btnShowTranslation)
        val btnDontRemember = findViewById<Button>(R.id.btnDontRemember)
        val btnRemember = findViewById<Button>(R.id.btnRemember)

        tvDictCount = findViewById(R.id.tvDictCount)
        llDictionaryList = findViewById(R.id.llDictionaryList)

        btnTabAdd.setOnClickListener { switchScreen(layoutAddScreen) }
        btnTabTrain.setOnClickListener {
            switchScreen(layoutTrainScreen)
            startTrainingSession()
        }
        btnTabDict.setOnClickListener {
            switchScreen(layoutDictScreen)
            refreshDictionaryList()
        }

        btnSpeakInput.setOnClickListener {
            val word = etEnglishWord.text.toString().trim()
            if (word.isNotEmpty()) voice.speak(word) else showToast("Сначала введи слово")
        }

        btnTranslate.setOnClickListener {
            val word = etEnglishWord.text.toString().trim()
            if (word.isEmpty()) {
                showToast("Введи слово для перевода")
            } else {
                translator.translate(word,
                    onSuccess = { etRussianWord.setText(it) },
                    onError = { showToast(it) }
                )
            }
        }

        btnSaveWord.setOnClickListener {
            val eng = etEnglishWord.text.toString().trim()
            val rus = etRussianWord.text.toString().trim()
            if (eng.isEmpty() || rus.isEmpty()) {
                showToast("Заполни оба поля перед сохранением")
                return@setOnClickListener
            }
            allWords.add(WordItem(eng, rus))
            storage.saveWords(allWords)
            etEnglishWord.text.clear()
            etRussianWord.text.clear()
            showToast("Слово «$eng» сохранено! Всего: ${allWords.size}")
        }

        btnAutoTrain.setOnClickListener {
            if (isAutoTraining) stopAutoTraining() else startAutoTraining()
        }

        btnSpeakCard.setOnClickListener {
            if (trainingQueue.isNotEmpty()) voice.speak(trainingQueue[0].english)
        }

        btnShowTranslation.setOnClickListener {
            if (trainingQueue.isNotEmpty()) tvCardRussian.visibility = View.VISIBLE
        }

        btnDontRemember.setOnClickListener {
            if (trainingQueue.isNotEmpty()) {
                trainingQueue.add(trainingQueue.removeAt(0))
                showNextCard()
            }
        }

        btnRemember.setOnClickListener {
            if (trainingQueue.isNotEmpty()) {
                trainingQueue.removeAt(0)
                showNextCard()
            }
        }
    }

    private fun switchScreen(targetScreen: LinearLayout) {
        stopAutoTraining()
        layoutAddScreen.visibility = if (targetScreen == layoutAddScreen) View.VISIBLE else View.GONE
        layoutTrainScreen.visibility = if (targetScreen == layoutTrainScreen) View.VISIBLE else View.GONE
        layoutDictScreen.visibility = if (targetScreen == layoutDictScreen) View.VISIBLE else View.GONE
    }

    private fun refreshDictionaryList() {
        tvDictCount.text = "Всего слов в словаре: ${allWords.size}"
        llDictionaryList.removeAllViews()

        if (allWords.isEmpty()) {
            val emptyText = TextView(this).apply {
                text = "Словарь пуст. Добавь слова на первой вкладке!"
                textSize = 16f
                setPadding(0, 24, 0, 0)
            }
            llDictionaryList.addView(emptyText)
            return
        }

        allWords.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 12, 0, 12)
            }

            val wordText = TextView(this).apply {
                text = "${item.english} — ${item.russian}"
                textSize = 18f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val speakBtn = Button(this).apply {
                text = "🔊"
                setOnClickListener { voice.speak(item.english) }
            }

            val deleteBtn = Button(this).apply {
                text = "🗑"
                setOnClickListener {
                    allWords.removeAt(index)
                    storage.saveWords(allWords)
                    refreshDictionaryList()
                    showToast("Слово «${item.english}» удалено")
                }
            }

            row.addView(wordText)
            row.addView(speakBtn)
            row.addView(deleteBtn)

            val divider = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
                setBackgroundColor(Color.LTGRAY)
            }

            llDictionaryList.addView(row)
            llDictionaryList.addView(divider)
        }
    }

    private fun startAutoTraining() {
        if (allWords.isEmpty()) {
            showToast("Сначала добавь слова в словарь!")
            return
        }
        if (trainingQueue.isEmpty()) trainingQueue.addAll(allWords.shuffled())

        val seconds = etInterval.text.toString().toLongOrNull() ?: 3L
        val delayMillis = if (seconds > 0) seconds * 1000L else 3000L

        isAutoTraining = true
        btnAutoTrain.text = "⏹ Стоп"

        autoRunnable = object : Runnable {
            override fun run() {
                if (!isAutoTraining) return
                if (trainingQueue.isEmpty()) trainingQueue.addAll(allWords.shuffled())

                val current = trainingQueue.removeAt(0)
                trainingQueue.add(current)

                tvCardEnglish.text = current.english
                tvCardRussian.text = current.russian
                tvCardRussian.visibility = View.VISIBLE
                voice.speak(current.english)

                autoHandler.postDelayed(this, delayMillis)
            }
        }
        autoHandler.post(autoRunnable!!)
    }

    private fun stopAutoTraining() {
        isAutoTraining = false
        btnAutoTrain.text = "▶ Старт авто"
        autoRunnable?.let { autoHandler.removeCallbacks(it) }
    }

    private fun startTrainingSession() {
        stopAutoTraining()
        trainingQueue.clear()
        trainingQueue.addAll(allWords.shuffled())
        showNextCard()
    }

    private fun showNextCard() {
        tvCardRussian.visibility = View.INVISIBLE
        if (trainingQueue.isEmpty()) {
            tvCardEnglish.text = if (allWords.isEmpty()) {
                "Словарь пока пуст.\nДобавь слова на первой вкладке!"
            } else {
                "Отлично! Все слова на сегодня повторены 🎉"
            }
            tvCardRussian.text = ""
        } else {
            val current = trainingQueue[0]
            tvCardEnglish.text = current.english
            tvCardRussian.text = current.russian
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        stopAutoTraining()
        voice.shutdown()
        translator.close()
        super.onDestroy()
    }
}
