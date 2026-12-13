package com.framex.app.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    @Test
    fun mapsAllTenSupportedLocaleTagsAndSystemDefault() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLocaleTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLocaleTag(""))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocaleTag("en"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromLocaleTag("es-ES"))
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLanguage.fromLocaleTag("zh-Hans-CN"))
        assertEquals(AppLanguage.PORTUGUESE_BR, AppLanguage.fromLocaleTag("pt_BR"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromLocaleTag("id-ID"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromLocaleTag("in"))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromLocaleTag("ru"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromLocaleTag("hi-IN"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromLocaleTag("ar-SA"))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.fromLocaleTag("ja-JP"))
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromLocaleTag("de-DE"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromLocaleTag("fr-FR"))
    }

    @Test
    fun hasTwelveEntriesIncludingSystemDefaultEnglishAndTenLanguages() {
        assertEquals(12, AppLanguage.entries.size)
    }
}
