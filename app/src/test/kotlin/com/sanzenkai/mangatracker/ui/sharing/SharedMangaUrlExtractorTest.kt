package com.sanzenkai.mangatracker.ui.sharing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedMangaUrlExtractorTest {
    @Test
    fun extractsDirectAndEmbeddedHttpLinks() {
        assertEquals(
            "https://example.test/manga/chapter-12",
            SharedMangaUrlExtractor.extract("https://example.test/manga/chapter-12"),
        )
        assertEquals(
            "https://example.test/manga/chapter-12",
            SharedMangaUrlExtractor.extract(
                "Sample manga\nhttps://example.test/manga/chapter-12.",
            ),
        )
    }

    @Test
    fun rejectsUnsupportedSchemesCredentialsAndInvalidHosts() {
        assertNull(SharedMangaUrlExtractor.extract("ftp://example.test/chapter-12"))
        assertNull(SharedMangaUrlExtractor.extract("https://user:pass@example.test/chapter-12"))
        assertNull(SharedMangaUrlExtractor.extract("https:///chapter-12"))
    }

    @Test
    fun rejectsOversizedSharedText() {
        assertNull(SharedMangaUrlExtractor.extract("x".repeat(8193)))
    }
}
