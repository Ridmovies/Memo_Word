package com.example.memoword

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class WordItem(
    val english: String,
    val russian: String
)

class WordStorage(context: Context) {
    private val prefs = context.getSharedPreferences("MemoWorldPrefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun saveWords(words: List<WordItem>) {
        val json = gson.toJson(words)
        prefs.edit().putString("words_list", json).apply()
    }

    fun loadWords(): MutableList<WordItem> {
        val json = prefs.getString("words_list", null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<WordItem>>() {}.type
        return gson.fromJson(json, type)
    }
}
