package com.example.memoword

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class WordItem(
    val english: String,
    val russian: String
)

data class DictionaryGroup(
    val name: String,
    val words: MutableList<WordItem> = mutableListOf()
)

class WordStorage(context: Context) {
    private val prefs = context.getSharedPreferences("MemoWorldPrefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        const val DEFAULT_DICT_NAME = "По умолчанию"
    }

    fun saveDictionaries(dictionaries: List<DictionaryGroup>) {
        val json = gson.toJson(dictionaries)
        prefs.edit().putString("dictionaries_list", json).apply()
    }

    fun loadDictionaries(): MutableList<DictionaryGroup> {
        val json = prefs.getString("dictionaries_list", null)
        if (json != null) {
            val type = object : TypeToken<MutableList<DictionaryGroup>>() {}.type
            val loaded: MutableList<DictionaryGroup> = gson.fromJson(json, type)
            if (loaded.isNotEmpty()) return loaded
        }

        // Если это первый запуск после обновления — переносим старые слова в «По умолчанию»
        val oldWordsJson = prefs.getString("words_list", null)
        val initialWords = if (oldWordsJson != null) {
            val type = object : TypeToken<MutableList<WordItem>>() {}.type
            gson.fromJson<MutableList<WordItem>>(oldWordsJson, type)
        } else {
            mutableListOf()
        }

        val defaultList = mutableListOf(DictionaryGroup(DEFAULT_DICT_NAME, initialWords))
        saveDictionaries(defaultList)
        return defaultList
    }
}
