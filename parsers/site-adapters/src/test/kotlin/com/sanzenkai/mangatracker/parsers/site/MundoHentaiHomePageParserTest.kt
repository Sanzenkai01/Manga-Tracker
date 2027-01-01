package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MundoHentaiHomePageParserTest {
    private val parser = MundoHentaiHomePageParser()
    private val fixture = javaClass.classLoader!!
        .getResource("fixtures/mundo-hentai-home.html")!!
        .readText()

    @Test
    fun acceptsOnlySameSitePostsAndSameSiteHttpsCoverImages() {
        val result = parser.parse(
            ParserDocument(
                pageUrl = "https://mundohentaioficial.com/",
                contentType = "text/html; charset=UTF-8",
                html = fixture,
            ),
        )

        assertTrue(result is MundoHentaiHomePageResult.Success)
        val posts = (result as MundoHentaiHomePageResult.Success).posts
        assertEquals(2, posts.size)
        assertEquals(
            "https://mundohentaioficial.com/hentai/release-example-one/",
            posts.first().url,
        )
        assertEquals(
            "https://mundohentaioficial.com/covers/release-one.jpg",
            posts.first().coverUrl,
        )
        assertNull(posts.last().coverUrl)
        assertTrue(posts.none { "ads.example" in it.url })
    }

    @Test
    fun rejectsHomePageThatResolvesOutsideConfiguredHost() {
        val result = parser.parse(
            ParserDocument(
                pageUrl = "https://outside.example/",
                contentType = "text/html",
                html = fixture,
            ),
        )

        assertTrue(result is MundoHentaiHomePageResult.Failure)
    }
}
