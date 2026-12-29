package com.sanzenkai.mangatracker.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DemonicEvolutionChapterNumberTest {
    @Test
    fun extractsNumberFromDemonicEvolutionChapterPath() {
        assertEquals(
            "146",
            DemonicEvolutionChapterNumber.fromUrl(
                "https://demonicrevolution.com/manga/demonic-evolution-chapter-146/",
            ),
        )
        assertEquals(
            "153.5",
            DemonicEvolutionChapterNumber.fromUrl(
                "https://www.demonicrevolution.com/manga/demonic-evolution-chapter-153-5/",
            ),
        )
    }

    @Test
    fun rejectsOtherHostsAndUnrecognizedPaths() {
        assertNull(
            DemonicEvolutionChapterNumber.fromUrl(
                "https://demonicrevolution.com.example.test/manga/demonic-evolution-chapter-146/",
            ),
        )
        assertNull(
            DemonicEvolutionChapterNumber.fromUrl(
                "https://example.test/manga/demonic-evolution-chapter-146/",
            ),
        )
        assertNull(
            DemonicEvolutionChapterNumber.fromUrl(
                "https://demonicrevolution.com/manga/other-chapter-146/",
            ),
        )
    }
}
