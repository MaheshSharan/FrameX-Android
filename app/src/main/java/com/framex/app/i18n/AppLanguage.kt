package com.framex.app.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Supported app languages: English default plus top 10 global locales.
 * Native names stay untranslated so users can always recognize their own language.
 */
enum class AppLanguage(val tag: String, val nativeName: String) {
    SYSTEM("", ""),
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    CHINESE_SIMPLIFIED("zh-CN", "简体中文"),
    PORTUGUESE_BR("pt-BR", "Português (Brasil)"),
    INDONESIAN("id", "Bahasa Indonesia"),
    RUSSIAN("ru", "Русский"),
    HINDI("hi", "हिन्दी"),
    ARABIC("ar", "العربية"),
    JAPANESE("ja", "日本語"),
    GERMAN("de", "Deutsch"),
    FRENCH("fr", "Français");

    companion object {
        @Volatile
        private var switchingLocale = false

        fun markSwitchingLocale() {
            switchingLocale = true
        }

        fun consumeSwitchingLocale(): Boolean {
            val wasSwitching = switchingLocale
            switchingLocale = false
            return wasSwitching
        }

        fun fromLocaleTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return SYSTEM
            val normalized = tag.replace('_', '-').lowercase()
            return when {
                normalized.startsWith("zh") -> CHINESE_SIMPLIFIED
                normalized.startsWith("pt") -> PORTUGUESE_BR
                normalized.startsWith("id") || normalized.startsWith("in") -> INDONESIAN
                else -> entries.firstOrNull {
                    it.tag.isNotEmpty() && normalized.startsWith(it.tag.lowercase())
                } ?: SYSTEM
            }
        }

        fun current(): AppLanguage {
            val locales = AppCompatDelegate.getApplicationLocales()
            return if (locales.isEmpty) SYSTEM else fromLocaleTag(locales.toLanguageTags())
        }

        fun apply(language: AppLanguage) {
            markSwitchingLocale()
            val locales = if (language == SYSTEM) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(language.tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}
