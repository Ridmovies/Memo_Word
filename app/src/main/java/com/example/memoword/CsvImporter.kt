package com.example.memoword

import android.content.Context
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

object CsvImporter {

    fun importFromUri(context: Context, uri: Uri, existingWords: List<WordItem>): List<WordItem> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return emptyList()

        // Проверяем первые 2 байта: если это "PK" (0x50, 0x4B), значит перед нами Excel (.xlsx)
        val isXlsx = bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

        val rows: List<List<String>> = if (isXlsx) {
            parseXlsxRows(bytes)
        } else {
            parseCsvRows(bytes)
        }

        val newWords = mutableListOf<WordItem>()
        val existingSet = existingWords.map { it.english.lowercase() }.toMutableSet()

        for (cols in rows) {
            var eng = ""
            var rus = ""

            if (cols.size >= 4) {
                // Формат Google Translate: [Язык1, Язык2, Фраза1, Фраза2]
                val lang1 = cols[0].lowercase()
                val phrase1 = cols[2].trim()
                val phrase2 = cols[3].trim()

                if (phrase1.equals("source", true) || phrase1.equals("исходный текст", true)) {
                    continue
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

        return newWords
    }

    // Разбор Excel (.xlsx) встроенными средствами Android
    private fun parseXlsxRows(bytes: ByteArray): List<List<String>> {
        val sharedStrings = mutableListOf<String>()
        var sheetBytes: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "xl/sharedStrings.xml") {
                    sharedStrings.addAll(parseSharedStrings(zis.readBytes()))
                } else if (entry.name == "xl/worksheets/sheet1.xml") {
                    sheetBytes = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        val sheet = sheetBytes ?: return emptyList()
        return parseSheetXml(sheet, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var eventType = parser.eventType
        var insideSi = false
        val currentText = StringBuilder()

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        insideSi = true
                        currentText.clear()
                    } else if (insideSi && parser.name == "t") {
                        currentText.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        list.add(currentText.toString())
                        insideSi = false
                    }
                }
            }
            eventType = parser.next()
        }
        return list
    }

    private fun parseSheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var eventType = parser.eventType
        var currentRow = mutableListOf<String>()
        var cellType: String? = null
        var cellValue = ""

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t")
                            cellValue = ""
                        }
                        "v", "t" -> {
                            val raw = parser.nextText()
                            cellValue = if (cellType == "s") {
                                val idx = raw.toIntOrNull() ?: -1
                                if (idx in sharedStrings.indices) sharedStrings[idx] else ""
                            } else {
                                raw
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "c") {
                        currentRow.add(cellValue)
                    } else if (parser.name == "row") {
                        if (currentRow.isNotEmpty()) rows.add(currentRow)
                    }
                }
            }
            eventType = parser.next()
        }
        return rows
    }

    // Разбор обычного текстового CSV / TSV
    private fun parseCsvRows(bytes: ByteArray): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(ByteArrayInputStream(bytes), Charsets.UTF_8)).use { reader ->
            reader.forEachLine { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) return@forEachLine
                val delimiter = when {
                    line.contains("\t") -> "\t"
                    line.contains(";") -> ";"
                    else -> ","
                }
                rows.add(parseCsvLine(line, delimiter[0]))
            }
        }
        return rows
    }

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
