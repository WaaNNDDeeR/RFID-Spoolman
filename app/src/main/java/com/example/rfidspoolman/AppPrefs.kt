package com.example.rfidspoolman

import android.content.res.Configuration

// Сохранение и загрузка настроек.
// Extension-функции на MainActivity: внутри модуля видят все internal-поля активити.

internal fun MainActivity.loadPrefs() {
    AppStrings.isEnglish = prefs.getBoolean("is_english", false)
    serverUrl = prefs.getString("server_url", "") ?: ""
    // Режим записи: 0 — 1 метка, 1 — 2 метки подряд, 2 — поток по 1 метке, 3 — поток по 2.
    // -1 — ключа ещё нет: мигрируем со старого «Количества меток».
    writeMode = prefs.getInt("write_mode", -1)
    if (writeMode < 0 || writeMode > 3) {
        writeMode = if (prefs.getInt("tag_count", 1) == 2) 1 else 0
    }
    themeMode = prefs.getInt("theme_mode", 0)
    showDonate = prefs.getBoolean("show_donate", true)
}

internal fun MainActivity.savePrefs() {
    prefs.edit()
        .putBoolean("is_english", AppStrings.isEnglish)
        .putString("server_url", serverUrl)
        .putInt("write_mode", writeMode)
        .putInt("theme_mode", themeMode)
        .putBoolean("show_donate", showDonate)
        .apply()
}

internal fun MainActivity.isDarkTheme(): Boolean {
    return when (themeMode) {
        1 -> true
        2 -> false
        else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
}
