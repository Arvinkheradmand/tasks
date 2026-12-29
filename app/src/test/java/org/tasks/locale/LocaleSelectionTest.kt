package org.tasks.locale

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LocaleSelectionTest {
    @Test
    fun prefersExactRegionalLocale() {
        val locales = listOf(
            Locale.forLanguageTag("pt"),
            Locale.forLanguageTag("pt-BR"),
        )

        assertEquals(1, findSelectedLocaleIndex(locales, Locale.forLanguageTag("pt-BR")))
    }

    @Test
    fun fallsBackToGenericLanguageWhenRegionIsUnavailable() {
        val locales = listOf(
            Locale.forLanguageTag("pt"),
            Locale.forLanguageTag("pt-BR"),
        )

        assertEquals(0, findSelectedLocaleIndex(locales, Locale.forLanguageTag("pt-PT")))
    }

    @Test
    fun prefersExactScriptAndRegion() {
        val locales = listOf(
            Locale.forLanguageTag("zh-CN"),
            Locale.forLanguageTag("zh-TW"),
        )

        assertEquals(1, findSelectedLocaleIndex(locales, Locale.forLanguageTag("zh-TW")))
    }

    @Test
    fun returnsNoSelectionForUnsupportedLanguage() {
        val locales = listOf(Locale.forLanguageTag("en"), Locale.forLanguageTag("fa"))

        assertEquals(-1, findSelectedLocaleIndex(locales, Locale.forLanguageTag("de-DE")))
    }
}
