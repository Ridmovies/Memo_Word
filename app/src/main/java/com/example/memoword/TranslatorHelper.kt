package com.example.memoword

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

class TranslatorHelper {
    private var isReady = false

    private val translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.RUSSIAN)
            .build()
    )

    init {
        val conditions = DownloadConditions.Builder().build()
        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener { isReady = true }
    }

    fun translate(word: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        if (!isReady) {
            onError("Словарь ещё загружается, нужен интернет...")
            return
        }
        translator.translate(word)
            .addOnSuccessListener { onSuccess(it) }
            .addOnFailureListener { onError("Ошибка перевода, введи вручную") }
    }

    fun close() {
        translator.close()
    }
}
