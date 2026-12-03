package com.example.memoword

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var storage: WordStorage
    private lateinit var settings: SettingsStorage
    private lateinit var voice: VoiceHelper
    private lateinit var translator: TranslatorHelper
    private lateinit var autoTrainer: AutoTrainer

    private val dictionaries = mutableListOf<DictionaryGroup>()
    private val trainingQueue = mutableListOf<WordItem>()
    private var currentWordItem: WordItem? = null

    private lateinit var layoutTrainScreen: LinearLayout
    private lateinit var layoutDictScreen: LinearLayout
    private lateinit var layoutSettingsScreen: LinearLayout
    private lateinit var spinnerTrainDict: Spinner
    private lateinit var spinnerManageDict: Spinner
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
    private lateinit var rvDictionaryList: RecyclerView
    private lateinit var wordAdapter: WordAdapter

    private val pickCsvLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val targetDict = getSelectedManageDict()
            try {
                val imported = CsvImporter.importFromUri(this, uri, targetDict.words)
                if (imported.isNotEmpty()) {
                    targetDict.words.addAll(imported)
                    storage.saveDictionaries(dictionaries)
                    refreshDictionaryList()
                    showToast("В «${targetDict.name}» добавлено слов: ${imported.size}!")
                } else {
                    showToast("Новых слов не найдено (возможно, все уже есть в этом словаре)")
                }
            } catch (e: Exception) {
                showToast("Ошибка чтения файла. Убедись, что выбран формат .xlsx или .csv")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        settings = SettingsStorage(this)
        settings.applySavedTheme()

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
        dictionaries.addAll(storage.loadDictionaries())

        val btnTabTrain = findViewById<Button>(R.id.btnTabTrain)
        val btnTabDict = findViewById<Button>(R.id.btnTabDict)
        val btnTabSettings = findViewById<Button>(R.id.btnTabSettings)

        layoutTrainScreen = findViewById(R.id.layoutTrainScreen)
        layoutDictScreen = findViewById(R.id.layoutDictScreen)
        layoutSettingsScreen = findViewById(R.id.layoutSettingsScreen)

        spinnerTrainDict = findViewById(R.id.spinnerTrainDict)
        spinnerManageDict = findViewById(R.id.spinnerManageDict)
        val btnNewDict = findViewById<Button>(R.id.btnNewDict)
        val btnDeleteDict = findViewById<Button>(R.id.btnDeleteDict)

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
        rvDictionaryList = findViewById(R.id.rvDictionaryList)
        rvDictionaryList.layoutManager = LinearLayoutManager(this)
        wordAdapter = WordAdapter(
            onSpeak = { item -> voice.speak(item.english) },
            onDelete = { index ->
                val currentDict = getSelectedManageDict()
                val removed = currentDict.words.removeAt(index)
                storage.saveDictionaries(dictionaries)
                refreshDictionaryList()
                showToast("Слово «${removed.english}» удалено")
            }
        )
        rvDictionaryList.adapter = wordAdapter

        // Восстанавливаем сохранённые настройки
        etDelayAfterFirst.setText(settings.delayAfterFirst)
        etDelayAfterSecond.setText(settings.delayAfterSecond)
        cbSpeakFirst.isChecked = settings.speakFirst
        cbSpeakSecond.isChecked = settings.speakSecond
        cbShowTranslation.isChecked = settings.showTranslation
        cbRandomOrder.isChecked = settings.randomOrder
        cbReverseMode.isChecked = settings.reverseMode

        val rgTheme = findViewById<RadioGroup>(R.id.rgTheme)
        when (settings.themeMode) {
            AppCompatDelegate.MODE_NIGHT_NO -> rgTheme.check(R.id.rbThemeLight)
            AppCompatDelegate.MODE_NIGHT_YES -> rgTheme.check(R.id.rbThemeDark)
            else -> rgTheme.check(R.id.rbThemeAuto)
        }

        rgTheme.setOnCheckedChangeListener { _, checkedId ->
            val newMode = when (checkedId) {
                R.id.rbThemeLight -> AppCompatDelegate.MODE_NIGHT_NO
                R.id.rbThemeDark -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            if (settings.themeMode != newMode) {
                settings.themeMode = newMode
            }
        }

        autoTrainer = AutoTrainer(voice) { word ->
            displayWordOnCard(word)
        }

        updateSpinners()
        startTrainingSession()

        spinnerTrainDict.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                startTrainingSession()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        spinnerManageDict.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                refreshDictionaryList()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnNewDict.setOnClickListener { showCreateDictDialog() }
        btnDeleteDict.setOnClickListener { deleteSelectedManageDict() }
        cbSpeakFirst.setOnCheckedChangeListener { _, isChecked -> settings.speakFirst = isChecked }
        cbSpeakSecond.setOnCheckedChangeListener { _, isChecked -> settings.speakSecond = isChecked }

        cbShowTranslation.setOnCheckedChangeListener { _, isChecked ->
            settings.showTranslation = isChecked
            tvCardSecondary.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
        }

        cbReverseMode.setOnCheckedChangeListener { _, isChecked ->
            settings.reverseMode = isChecked
            currentWordItem?.let { displayWordOnCard(it) }
        }

        cbRandomOrder.setOnCheckedChangeListener { _, isChecked ->
            settings.randomOrder = isChecked
            if (!autoTrainer.isRunning) startTrainingSession() else trainingQueue.clear()
        }

        val tvSpeechRate = findViewById<TextView>(R.id.tvSpeechRate)
        val sbSpeechRate = findViewById<SeekBar>(R.id.sbSpeechRate)
        val savedProgress = settings.speechRateProgress
        sbSpeechRate.progress = savedProgress
        val initialRate = (5 + savedProgress) / 10.0f
        tvSpeechRate.text = String.format("Скорость английской речи: %.1fx", initialRate)
        voice.setEnglishRate(initialRate)

        sbSpeechRate.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                settings.speechRateProgress = progress
                val rate = (5 + progress) / 10.0f
                tvSpeechRate.text = String.format("Скорость английской речи: %.1fx", rate)
                voice.setEnglishRate(rate)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnTabTrain.setOnClickListener {
            saveIntervalSettings()
            switchScreen(layoutTrainScreen)
            startTrainingSession()
        }

        btnTabDict.setOnClickListener {
            saveIntervalSettings()
            switchScreen(layoutDictScreen)
            refreshDictionaryList()
        }

        btnTabSettings.setOnClickListener { switchScreen(layoutSettingsScreen) }
        btnImportCsv.setOnClickListener { pickCsvLauncher.launch("*/*") }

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
            val targetDict = getSelectedManageDict()
            targetDict.words.add(WordItem(eng, rus))
            storage.saveDictionaries(dictionaries)
            etEnglishWord.text.clear()
            etRussianWord.text.clear()
            refreshDictionaryList()
            showToast("Сохранено в «${targetDict.name}»!")
        }

        btnAutoTrain.setOnClickListener {
            if (autoTrainer.isRunning) {
                stopAuto()
            } else {
                val activeWords = getActiveTrainingWords()
                if (activeWords.isEmpty()) {
                    showToast("В выбранном словаре пока нет слов!")
                    return@setOnClickListener
                }
                saveIntervalSettings()
                val afterFirst = etDelayAfterFirst.text.toString().replace(',', '.').toDoubleOrNull() ?: 1.5
                val afterSecond = etDelayAfterSecond.text.toString().replace(',', '.').toDoubleOrNull() ?: 2.5
                btnAutoTrain.text = "⏹ Стоп"
                autoTrainer.start(
                    trainingQueue, activeWords, afterFirst, afterSecond,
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
            val activeWords = getActiveTrainingWords()
            if (activeWords.isEmpty()) return@setOnClickListener
            if (trainingQueue.isEmpty()) {
                trainingQueue.addAll(if (cbRandomOrder.isChecked) activeWords.shuffled() else activeWords)
            }
            displayWordOnCard(trainingQueue.removeAt(0))
        }
    }

    private fun saveIntervalSettings() {
        settings.delayAfterFirst = etDelayAfterFirst.text.toString().trim().ifEmpty { "1.5" }
        settings.delayAfterSecond = etDelayAfterSecond.text.toString().trim().ifEmpty { "2.5" }
    }

    private fun updateSpinners() {
        val manageNames = dictionaries.map { it.name }
        val manageAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, manageNames)
        spinnerManageDict.adapter = manageAdapter

        val trainNames = listOf("Все словари") + manageNames
        val trainAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, trainNames)
        spinnerTrainDict.adapter = trainAdapter
    }

    private fun getSelectedManageDict(): DictionaryGroup {
        val pos = spinnerManageDict.selectedItemPosition
        return if (pos in dictionaries.indices) dictionaries[pos] else dictionaries[0]
    }

    private fun getActiveTrainingWords(): List<WordItem> {
        val pos = spinnerTrainDict.selectedItemPosition
        return if (pos <= 0) {
            dictionaries.flatMap { it.words }
        } else {
            val dictIndex = pos - 1
            if (dictIndex in dictionaries.indices) dictionaries[dictIndex].words else emptyList()
        }
    }

    private fun showCreateDictDialog() {
        val input = EditText(this).apply { hint = "Например: Глаголы или Для работы" }
        AlertDialog.Builder(this)
            .setTitle("Новый словарь")
            .setView(input)
            .setPositiveButton("Создать") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) {
                    showToast("Введи название словаря")
                } else if (dictionaries.any { it.name.equals(name, ignoreCase = true) }) {
                    showToast("Такой словарь уже есть")
                } else {
                    dictionaries.add(DictionaryGroup(name))
                    storage.saveDictionaries(dictionaries)
                    updateSpinners()
                    spinnerManageDict.setSelection(dictionaries.size - 1)
                    showToast("Словарь «$name» создан!")
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun deleteSelectedManageDict() {
        val pos = spinnerManageDict.selectedItemPosition
        if (pos <= 0) {
            showToast("Словарь «По умолчанию» удалить нельзя")
            return
        }
        val target = dictionaries[pos]
        AlertDialog.Builder(this)
            .setTitle("Удалить словарь?")
            .setMessage("Словарь «${target.name}» и все слова в нём (${target.words.size} шт.) будут удалены.")
            .setPositiveButton("Удалить") { _, _ ->
                dictionaries.removeAt(pos)
                storage.saveDictionaries(dictionaries)
                updateSpinners()
                refreshDictionaryList()
                showToast("Словарь «${target.name}» удалён")
            }
            .setNegativeButton("Отмена", null)
            .show()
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
        val currentDict = getSelectedManageDict()
        tvDictCount.text = "Слов в «${currentDict.name}»: ${currentDict.words.size}"
        wordAdapter.submitList(currentDict.words)
    }

    private fun startTrainingSession() {
        stopAuto()
        trainingQueue.clear()
        currentWordItem = null
        val activeWords = getActiveTrainingWords()
        if (activeWords.isEmpty()) {
            tvCardPrimary.text = "В выбранном словаре пусто.\nДобавь слова на вкладке «Словарь»!"
            tvCardSecondary.text = ""
        } else {
            trainingQueue.addAll(if (cbRandomOrder.isChecked) activeWords.shuffled() else activeWords)
            displayWordOnCard(trainingQueue.removeAt(0))
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        saveIntervalSettings()
        stopAuto()
        voice.shutdown()
        translator.close()
        super.onDestroy()
    }
}
