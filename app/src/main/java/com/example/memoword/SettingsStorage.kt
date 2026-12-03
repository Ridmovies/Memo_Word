package com.example.memoword

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

class SettingsStorage(context: Context) {
    private val prefs = context.getSharedPreferences("MemoWorldSettings", Context.MODE_PRIVATE)

    var themeMode: Int
        get() = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        set(value) {
            prefs.edit().putInt("theme_mode", value).apply()
            AppCompatDelegate.setDefaultNightMode(value)
        }

    var delayAfterFirst: String
        get() = prefs.getString("delay_first", "1.5") ?: "1.5"
        set(value) = prefs.edit().putString("delay_first", value).apply()

    var delayAfterSecond: String
        get() = prefs.getString("delay_second", "2.5") ?: "2.5"
        set(value) = prefs.edit().putString("delay_second", value).apply()

    var speakFirst: Boolean
        get() = prefs.getBoolean("speak_first", true)
        set(value) = prefs.edit().putBoolean("speak_first", value).apply()

    var speakSecond: Boolean
        get() = prefs.getBoolean("speak_second", true)
        set(value) = prefs.edit().putBoolean("speak_second", value).apply()

    var showTranslation: Boolean
        get() = prefs.getBoolean("show_translation", true)
        set(value) = prefs.edit().putBoolean("show_translation", value).apply()

    var randomOrder: Boolean
        get() = prefs.getBoolean("random_order", true)
        set(value) = prefs.edit().putBoolean("random_order", value).apply()

    var reverseMode: Boolean
        get() = prefs.getBoolean("reverse_mode", false)
        set(value) = prefs.edit().putBoolean("reverse_mode", value).apply()

    var speechRateProgress: Int
        get() = prefs.getInt("speech_rate_progress", 5)
        set(value) = prefs.edit().putInt("speech_rate_progress", value).apply()

    fun applySavedTheme() {
        AppCompatDelegate.setDefaultNightMode(themeMode)
    }
}
