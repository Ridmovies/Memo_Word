package com.example.memoword

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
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
    private lateinit var autoTrainer: AutoTrainer

    private val allWords = mutableListOf<WordItem>()
    private val trainingQueue = mutableListOf<WordItem>()

    private lateinit var layoutAddScreen: LinearLayout
    private lateinit var layoutTrainScreen: LinearLayout
    private lateinit var layoutDictScreen: LinearLayout
    private lateinit var etEnglishWord: EditText
    private lateinit var etRussianWord: EditText
    private lateinit var etDelayAfterEng: EditText
    private lateinit var etDelayAfterRus: EditText
    private lateinit var cbSpeakEng: CheckBox
    private lateinit var cbSpeakRus: CheckBox
    private lateinit var cbShowRus: CheckBox
    private lateinit var cbRandomOrder: CheckBox
    private lateinit var btnAutoTrain: Button
    private lateinit var tvCardEnglish: TextView
    private lateinit var tvCardRussian: TextView
    private lateinit var tvDictCount: TextView
    private lateinit var llDictionaryList: LinearLayout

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

        etDelayAfterEng = findViewById(R.id.etDelayAfterEng)
        etDelayAfterRus = findViewById(R.id.etDelayAfterRus)
        cbSpeakEng = findViewById(R.id.cbSpeakEng)
        cbSpeakRus = findViewById(R.id.cbSpeakRus)
        cbShowRus = findViewById(R.id.cbShowRus)
        cbRandomOrder = findViewById(R.id.cbRandomOrder)
        btnAutoTrain = findViewById(R.id.btnAutoTrain)
        tvCardEnglish = findViewById(R.id.tvCardEnglish)
        tvCardRussian = findViewById(R.id.tvCardRussian)
        val btnSpeakCard = findViewById<Button>(R.id.btnSpeakCard)
        val btnNextCard = findViewById<Button>(R.id.btnNextCard)

        tvDictCount = findViewById(R.id.tvDictCount)
        llDictionaryList = findViewById(R.id.llDictionaryList)

        autoTrainer = AutoTrainer(voice) { word ->
            displayWordOnCard(word)
        }

        cbShowRus.setOnCheckedChangeListener { _, isChecked ->
            tvCardRussian.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
        }

        // Если переключили галочку рандома — перестраиваем очередь под новый режим
        cbRandomOrder.setOnCheckedChangeListener { _, _ ->
            if (!autoTrainer.isRunning) {
                startTrainingSession()
            } else {
                trainingQueue.clear()
            }
        }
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
            if (autoTrainer.isRunning) {
                stopAuto()
            } else {
                if (allWords.isEmpty()) {
                    showToast("Сначала добавь слова в словарь!")
                    return@setOnClickListener
                }
                val afterEng = etDelayAfterEng.text.toString().replace(',', '.').toDoubleOrNull() ?: 1.5
                val afterRus = etDelayAfterRus.text.toString().replace(',', '.').toDoubleOrNull() ?: 2.5
                btnAutoTrain.text = "⏹ Стоп"
                autoTrainer.start(
                    trainingQueue, allWords, afterEng, afterRus,
                    cbSpeakEng.isChecked, cbSpeakRus.isChecked, cbRandomOrder.isChecked
                )
            }
        }

        btnSpeakCard.setOnClickListener {
            val currentWord = tvCardEnglish.text.toString()
            if (allWords.isNotEmpty() && currentWord.isNotEmpty()) {
                voice.speak(currentWord)
            }
        }

        btnNextCard.setOnClickListener {
            stopAuto()
            if (allWords.isEmpty()) return@setOnClickListener
            if (trainingQueue.isEmpty()) {
                trainingQueue.addAll(if (cbRandomOrder.isChecked) allWords.shuffled() else allWords)
            }
            val next = trainingQueue.removeAt(0)
            displayWordOnCard(next)
        }
    }

    private fun displayWordOnCard(word: WordItem) {
        tvCardEnglish.text = word.english
        tvCardRussian.text = word.russian
        tvCardRussian.visibility = if (cbShowRus.isChecked) View.VISIBLE else View.INVISIBLE
    }

    private fun stopAuto() {
        autoTrainer.stop()
        btnAutoTrain.text = "▶ Старт авто"
    }

    private fun switchScreen(targetScreen: LinearLayout) {
        stopAuto()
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

    private fun startTrainingSession() {
        stopAuto()
        trainingQueue.clear()
        if (allWords.isEmpty()) {
            tvCardEnglish.text = "Словарь пока пуст.\nДобавь слова на первой вкладке!"
            tvCardRussian.text = ""
        } else {
            trainingQueue.addAll(if (cbRandomOrder.isChecked) allWords.shuffled() else allWords)
            val first = trainingQueue.removeAt(0)
            displayWordOnCard(first)
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        stopAuto()
        voice.shutdown()
        translator.close()
        super.onDestroy()
    }
}
