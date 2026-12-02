package com.example.memoword

import android.widget.SeekBar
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
import androidx.activity.result.contract.ActivityResultContracts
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
    private var currentWordItem: WordItem? = null

    private lateinit var layoutTrainScreen: LinearLayout
    private lateinit var layoutDictScreen: LinearLayout
    private lateinit var layoutSettingsScreen: LinearLayout
    private lateinit var etEnglishWord: EditText
    private lateinit var etRussianWord: EditText
    private lateinit var etDelayAfterFirst: EditText
    private lateinit var etDelayAfterSecond: EditText
    private lateinit var cbSpeakFirst: CheckBox
    private lateinit var cbSpeakSecond: CheckBox
    private lateinit var cbShowTranslation: CheckBox
    private lateinit var cbRandomOrder: CheckBox
    private lateinit var cbReverseMode: CheckBox
    private lateinit var btnAutoTrain: Button
    private lateinit var tvCardPrimary: TextView
    private lateinit var tvCardSecondary: TextView
    private lateinit var tvDictCount: TextView
    private lateinit var llDictionaryList: LinearLayout

    private val pickCsvLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val imported = CsvImporter.importFromUri(this, uri, allWords)
                if (imported.isNotEmpty()) {
                    allWords.addAll(imported)
                    storage.saveWords(allWords)
                    refreshDictionaryList()
                    showToast("Добавлено новых слов: ${imported.size}!")
                } else {
                    showToast("Новых слов не найдено (возможно, все уже есть в словаре)")
                }
            } catch (e: Exception) {
                showToast("Ошибка чтения файла. Убедись, что выбран формат .xlsx или .csv")
            }
        }
    }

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

        val btnTabTrain = findViewById<Button>(R.id.btnTabTrain)
        val btnTabDict = findViewById<Button>(R.id.btnTabDict)
        val btnTabSettings = findViewById<Button>(R.id.btnTabSettings)


        layoutTrainScreen = findViewById(R.id.layoutTrainScreen)
        layoutDictScreen = findViewById(R.id.layoutDictScreen)
        layoutSettingsScreen = findViewById(R.id.layoutSettingsScreen)

        etEnglishWord = findViewById(R.id.etEnglishWord)
        etRussianWord = findViewById(R.id.etRussianWord)
        val btnTranslate = findViewById<Button>(R.id.btnTranslate)
        val btnSpeakInput = findViewById<Button>(R.id.btnSpeakInput)
        val btnSaveWord = findViewById<Button>(R.id.btnSaveWord)
        val btnImportCsv = findViewById<Button>(R.id.btnImportCsv)

        etDelayAfterFirst = findViewById(R.id.etDelayAfterFirst)
        etDelayAfterSecond = findViewById(R.id.etDelayAfterSecond)
        cbSpeakFirst = findViewById(R.id.cbSpeakFirst)
        cbSpeakSecond = findViewById(R.id.cbSpeakSecond)
        cbShowTranslation = findViewById(R.id.cbShowTranslation)
        cbRandomOrder = findViewById(R.id.cbRandomOrder)
        cbReverseMode = findViewById(R.id.cbReverseMode)
        btnAutoTrain = findViewById(R.id.btnAutoTrain)
        tvCardPrimary = findViewById(R.id.tvCardPrimary)
        tvCardSecondary = findViewById(R.id.tvCardSecondary)
        val btnSpeakCard = findViewById<Button>(R.id.btnSpeakCard)
        val btnNextCard = findViewById<Button>(R.id.btnNextCard)

        tvDictCount = findViewById(R.id.tvDictCount)
        llDictionaryList = findViewById(R.id.llDictionaryList)

        autoTrainer = AutoTrainer(voice) { word ->
            displayWordOnCard(word)
        }

        startTrainingSession()

        cbShowTranslation.setOnCheckedChangeListener { _, isChecked ->
            tvCardSecondary.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
        }

        cbReverseMode.setOnCheckedChangeListener { _, _ ->
            currentWordItem?.let { displayWordOnCard(it) }
        }

        cbRandomOrder.setOnCheckedChangeListener { _, _ ->
            if (!autoTrainer.isRunning) {
                startTrainingSession()
            } else {
                trainingQueue.clear()
            }
        }

        val tvSpeechRate = findViewById<TextView>(R.id.tvSpeechRate)
        val sbSpeechRate = findViewById<SeekBar>(R.id.sbSpeechRate)

        sbSpeechRate.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val rate = (5 + progress) / 10.0f
                tvSpeechRate.text = String.format("Скорость английской речи: %.1fx", rate)
                voice.setEnglishRate(rate)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnTabTrain.setOnClickListener {
            switchScreen(layoutTrainScreen)
            if (currentWordItem == null) startTrainingSession()
        }


        btnTabDict.setOnClickListener {
            switchScreen(layoutDictScreen)
            refreshDictionaryList()
        }

        btnTabSettings.setOnClickListener {
            switchScreen(layoutSettingsScreen)
        }

        btnImportCsv.setOnClickListener {
            pickCsvLauncher.launch("*/*")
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
            refreshDictionaryList()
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
                val afterFirst = etDelayAfterFirst.text.toString().replace(',', '.').toDoubleOrNull() ?: 1.5
                val afterSecond = etDelayAfterSecond.text.toString().replace(',', '.').toDoubleOrNull() ?: 2.5
                btnAutoTrain.text = "⏹ Стоп"
                autoTrainer.start(
                    trainingQueue, allWords, afterFirst, afterSecond,
                    cbSpeakFirst.isChecked, cbSpeakSecond.isChecked,
                    cbRandomOrder.isChecked, cbReverseMode.isChecked
                )
            }
        }

        btnSpeakCard.setOnClickListener {
            currentWordItem?.let { voice.speak(it.english) }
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
        currentWordItem = word
        if (cbReverseMode.isChecked) {
            tvCardPrimary.text = word.russian
            tvCardSecondary.text = word.english
        } else {
            tvCardPrimary.text = word.english
            tvCardSecondary.text = word.russian
        }
        tvCardSecondary.visibility = if (cbShowTranslation.isChecked) View.VISIBLE else View.INVISIBLE
    }

    private fun stopAuto() {
        autoTrainer.stop()
        btnAutoTrain.text = "▶ Старт авто"
    }

    private fun switchScreen(targetScreen: LinearLayout) {
        stopAuto()
        layoutTrainScreen.visibility = if (targetScreen == layoutTrainScreen) View.VISIBLE else View.GONE
        layoutDictScreen.visibility = if (targetScreen == layoutDictScreen) View.VISIBLE else View.GONE
        layoutSettingsScreen.visibility = if (targetScreen == layoutSettingsScreen) View.VISIBLE else View.GONE
    }

    private fun refreshDictionaryList() {
        tvDictCount.text = "Всего слов в словаре: ${allWords.size}"
        llDictionaryList.removeAllViews()

        if (allWords.isEmpty()) {
            val emptyText = TextView(this).apply {
                text = "Словарь пуст. Добавь первое слово выше или импортируй таблицу!"
                textSize = 16f
                setPadding(0, 16, 0, 0)
            }
            llDictionaryList.addView(emptyText)
            return
        }

        allWords.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 10, 0, 10)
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
        currentWordItem = null
        if (allWords.isEmpty()) {
            tvCardPrimary.text = "Словарь пока пуст.\nПерейди в «Словарь»!"
            tvCardSecondary.text = ""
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
