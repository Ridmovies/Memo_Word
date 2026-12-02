package com.example.memoword

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader

object CsvImporter {

    fun importFromUri(context: Context, uri: Uri, existingWords: List<WordItem>): List<WordItem> {
        val newWords = mutableListOf<WordItem>()
        // Запоминаем уже существующие слова в нижнем регистре, чтобы не плодить дубликаты
        val existingSet = existingWords.map { it.english.lowercase() }.toMutableSet()

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                reader.forEachLine { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty()) return@forEachLine

                    // Определяем разделитель: табуляция (.tsv), точка с запятой или запятая (.csv)
                    val delimiter = when {
                        line.contains("\t") -> "\t"
                        line.contains(";") -> ";"
                        else -> ","
                    }

                    val cols = parseCsvLine(line, delimiter[0])

                    var eng = ""
                    var rus = ""

                    if (cols.size >= 4) {
                        // Формат экспорта Google Translate: [Язык1, Язык2, Фраза1, Фраза2]
                        val lang1 = cols[0].lowercase()
                        val phrase1 = cols[2].trim()
                        val phrase2 = cols[3].trim()

                        // Пропускаем строку заголовка, если она есть
                        if (phrase1.equals("source", true) || phrase1.equals("исходный текст", true)) {
                            return@forEachLine
                        }

                        if (lang1.contains("рус") || lang1.contains("rus")) {
                            rus = phrase1
                            eng = phrase2
                        } else {
                            eng = phrase1
                            rus = phrase2
                        }
                    } else if (cols.size >= 2) {
                        // Простой формат из 2 колонок: [Английский, Русский]
                        eng = cols[0].trim()
                        rus = cols[1].trim()
                    }

                    if (eng.isNotEmpty() && rus.isNotEmpty() && !existingSet.contains(eng.lowercase())) {
                        newWords.add(WordItem(eng, rus))
                        existingSet.add(eng.lowercase())
                    }
                }
            }
        }
        return newWords
    }

    // Аккуратный разбор строки с учётом кавычек (если внутри фразы есть запятые)
    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false

        for (char in line) {
            when {
                char == '"' -> inQuotes = !inQuotes
                char == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(char)
            }
        }
        result.add(current.toString().trim())
        return result
    }
}
