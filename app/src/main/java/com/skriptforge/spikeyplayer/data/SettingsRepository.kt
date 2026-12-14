package com.skriptforge.spikeyplayer.data

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository {

    private val _currentLanguage = MutableStateFlow(
        AppCompatDelegate.getApplicationLocales().get(0)?.language ?: "de"
    )
    val currentLanguage = _currentLanguage.asStateFlow()

    fun setLanguage(languageCode: String) {
        val appLocale: LocaleListCompat = LocaleListCompat.forLanguageTags(languageCode)
        AppCompatDelegate.setApplicationLocales(appLocale)
        _currentLanguage.value = languageCode
    }
}
