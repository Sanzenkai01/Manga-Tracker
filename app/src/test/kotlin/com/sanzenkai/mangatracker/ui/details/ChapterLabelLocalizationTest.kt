package com.sanzenkai.mangatracker.ui.details

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterLabelLocalizationTest {
    @Test
    fun savedEnglishChapterLabelsUsePortugueseChapterWord() {
        assertEquals(
            "Capítulo 79",
            localizeChapterLabel("Chapter 79", Locale.forLanguageTag("pt-BR")),
        )
        assertEquals(
            "Capítulo 79",
            localizeChapterLabel("Cap. 79", Locale.forLanguageTag("pt-BR")),
        )
    }

    @Test
    fun englishLabelsArePreservedOutsidePortuguese() {
        assertEquals(
            "Chapter 79",
            localizeChapterLabel("Chapter 79", Locale.ENGLISH),
        )
    }
}
