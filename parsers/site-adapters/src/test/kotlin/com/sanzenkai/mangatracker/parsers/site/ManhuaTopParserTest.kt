package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.core.parser.engine.ParserRegistry
import com.sanzenkai.mangatracker.core.parser.engine.SiteDiscoveryEngine
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManhuaTopParserTest {
    @Test
    fun parsesValidatedNewestWindowWithoutClaimingCompleteness() {
        val result = SiteDiscoveryEngine(
            ParserRegistry(MangaSiteParsers.default()),
        ).discover(document())

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("Overgeared", page.title)
        assertEquals(
            "https://cache.manhuatop.org/images/2020/05/post_72425_image.jpg",
            page.originalCoverUrl,
        )
        assertEquals(
            "https://manhuatop.org/manhua/overgeared-org/",
            page.seriesUrl,
        )
        assertEquals("Chapter 350", page.currentChapter?.label)
        assertEquals(
            listOf("Chapter 350", "Chapter 349", "Chapter 348"),
            page.chapters.map { it.label },
        )
        assertTrue(page.isLatestChapterKnown)
        assertFalse(page.isChapterListComplete)
    }

    @Test
    fun rejectsEndpointFailureWithoutALatestChapter() {
        val result = ManhuaTopParser().parse(
            ParserDocument(
                pageUrl = "https://manhuatop.org/manhua/overgeared-org/",
                contentType = "text/html",
                html = fixture("fixtures/manhuatop-series.html"),
                requestedUrl = "https://manhuatop.org/manhua/overgeared-org/",
                supplementalData = mapOf(
                    ManhuaTopParser.CHAPTERS_FAILURE_KEY to "The chapter API could not be reached.",
                ),
            ),
        )

        assertTrue(result is SiteParseResult.RequiresConfiguration)
        assertFalse(
            (result as SiteParseResult.RequiresConfiguration).preview?.isLatestChapterKnown == true,
        )
    }

    @Test
    fun usesChapter173WhenItIsPresentInTheFetchedWindow() {
        val response = """
            {
              "items": [
                {"id":"995005","mangaId":"72425","slug":"chapter-350","title":"Chapter 350","date":"2026-11-27T14:01:29Z","path":"/manhua/overgeared-org/chapter-350/"},
                {"id":"995004","mangaId":"72425","slug":"chapter-349","title":"Chapter 349","date":"2026-11-20T14:01:15Z","path":"/manhua/overgeared-org/chapter-349/"},
                {"id":"900173","mangaId":"72425","slug":"chapter-173","title":"Chapter 173","date":"2025-01-01T00:00:00Z","path":"/manhua/overgeared-org/chapter-173/"}
              ],
              "page":1,
              "hasMore":false,
              "total":363,
              "order":"desc"
            }
        """.trimIndent()
        val result = ManhuaTopParser().parse(
            ParserDocument(
                pageUrl = "https://manhuatop.org/manhua/overgeared-org/",
                contentType = "text/html",
                html = fixture("fixtures/manhuatop-series.html"),
                requestedUrl =
                    "https://manhuatop.org/manhua/overgeared-org/chapter-173/",
                supplementalData = mapOf(
                    ManhuaTopParser.CHAPTERS_RESPONSE_KEY to response,
                ),
            ),
        )

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("Chapter 173", page.currentChapter?.label)
        assertTrue(page.chapters.any { it.label == "Chapter 173" })
    }

    private fun document(
        pageUrl: String = "https://manhuatop.org/manhua/overgeared-org/",
        requestedUrl: String = pageUrl,
    ) = ParserDocument(
        pageUrl = pageUrl,
        contentType = "text/html",
        html = fixture("fixtures/manhuatop-series.html"),
        requestedUrl = requestedUrl,
        supplementalData = mapOf(
            ManhuaTopParser.CHAPTERS_RESPONSE_KEY to fixture("fixtures/manhuatop-chapters.json"),
        ),
    )

    private fun fixture(path: String): String {
        val stream = javaClass.classLoader!!.getResourceAsStream(path)
            ?: error("Missing test fixture: $path")
        return stream.use { input -> String(input.readBytes(), StandardCharsets.UTF_8) }
    }
}
