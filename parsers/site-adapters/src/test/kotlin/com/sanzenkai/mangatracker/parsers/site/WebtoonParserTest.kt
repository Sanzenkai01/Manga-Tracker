package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebtoonParserTest {
    private val parser = WebtoonParser()

    @Test
    fun parsesOnlyEpisodeMetadataFromTheOfficialFeed() {
        val result = parser.parse(document())

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("Example Tower", page.title)
        assertEquals(
            "https://swebtoon-phinf.pstatic.net/example-cover.jpg",
            page.originalCoverUrl,
        )
        assertEquals(
            "https://www.webtoons.com/en/fantasy/example-tower/list?title_no=95",
            page.seriesUrl,
        )
        assertEquals(
            listOf("653", "652", "651"),
            page.chapters.map { it.label.substringAfterLast("Episode ") },
        )
        assertTrue(page.currentChapter?.label?.startsWith("[Season 3] Ep. 235") == true)
        assertTrue(page.currentChapter?.url?.contains("episode_no=653") == true)
        assertTrue(page.chapters.none { it.url.contains("images.example.test") })
        assertTrue(page.isLatestChapterKnown)
        assertFalse(page.isChapterListComplete)
    }

    @Test
    fun rejectsFeedItemsOutOfOrderInsteadOfClaimingTheLatestEpisode() {
        val modifiedFeed = fixture().replace("episode_no=652", "episode_no=654")
        val result = parser.parse(document(feed = modifiedFeed))

        assertTrue(result is SiteParseResult.RequiresConfiguration)
        assertFalse(
            (result as SiteParseResult.RequiresConfiguration).preview?.isLatestChapterKnown == true,
        )
    }

    @Test
    fun onlyAcceptsOfficialWebtoonHostsAndSeriesRoutes() {
        assertTrue(
            WebtoonParser.routeFor(
                "https://www.webtoons.com/en/fantasy/example-tower/list?title_no=95",
            ) != null,
        )
        assertTrue(
            WebtoonParser.routeFor(
                "https://www.webtoons.com/en/fantasy/example-tower/season-3-ep-235/viewer?title_no=95&episode_no=653",
            )?.episodeNo == 653L,
        )
        assertNull(
            WebtoonParser.routeFor(
                "https://www.webtoons.com.example.test/en/fantasy/example-tower/list?title_no=95",
            ),
        )
        assertNull(
            WebtoonParser.routeFor(
                "https://www.webtoons.com/en/fantasy/example-tower/list?title_no=95&title_no=96",
            ),
        )
    }

    private fun document(feed: String = fixture()) = ParserDocument(
        pageUrl = "https://www.webtoons.com/en/fantasy/example-tower/rss?title_no=95",
        contentType = "application/rss+xml; charset=UTF-8",
        html = feed,
        requestedUrl =
            "https://www.webtoons.com/en/fantasy/example-tower/season-3-ep-234/viewer?title_no=95&episode_no=652",
    )

    private fun fixture(): String =
        requireNotNull(javaClass.getResource("/fixtures/webtoon/series-feed.xml")) {
            "Missing WEBTOON RSS parser fixture."
        }.readText()
}
