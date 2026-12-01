package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MangaDexParserTest {
    private val parser = MangaDexParser()
    private var originalLocale = Locale.getDefault()

    @Before
    fun useBrazilianPortugueseForLocalizedLabels() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    @After
    fun restoreDefaultLocale() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun parsesMangaDetailsAndDeduplicatesTranslationsUsingThePreferredLanguage() {
        val result = parser.parse(document(preferredLanguage = "pt-br"))

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("Saga de Exemplo", page.title)
        assertEquals(
            "https://uploads.mangadex.org/covers/6b958848-c885-4735-9201-12ee77abcb3c/cover.jpg.256.jpg",
            page.originalCoverUrl,
        )
        assertEquals(
            listOf("a0a2de9b-93f5-4e69-add7-4ee80abdf5f5", "9dd73eec-c6f7-4617-a6f5-8e683933b811"),
            page.chapters.map { it.sourceKey.substringAfter("mangadex:") },
        )
        assertEquals("A descoberta — Capítulo 173", page.currentChapter?.label)
        assertEquals(
            "https://mangadex.org/chapter/a0a2de9b-93f5-4e69-add7-4ee80abdf5f5",
            page.currentChapter?.url,
        )
        assertEquals("https://mangadex.org/title/6b958848-c885-4735-9201-12ee77abcb3c", page.seriesUrl)
        assertTrue(page.isLatestChapterKnown)
        assertFalse(page.isChapterListComplete)
    }

    @Test
    fun selectsEnglishTranslationWhenThatMatchesTheDeviceLanguage() {
        val result = parser.parse(
            document(
                preferredLanguage = "en",
                requestedUrl = "https://mangadex.org/title/6b958848-c885-4735-9201-12ee77abcb3c",
            ),
        )

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("The discovery — Capítulo 173", page.currentChapter?.label)
        assertEquals(
            "https://mangadex.org/chapter/b31bdb6a-7460-40e3-b130-45ac1131f4cd",
            page.currentChapter?.url,
        )
    }

    @Test
    fun keepsTheChapterFromTheInputLinkWhenItsNumberIsInTheRecentWindow() {
        val result = parser.parse(
            document(
                preferredLanguage = "pt-br",
                requestedUrl = "https://mangadex.org/chapter/b31bdb6a-7460-40e3-b130-45ac1131f4cd",
                requestedChapterJson = fixture("requested-chapter.json")
                    .replace(
                        "a0a2de9b-93f5-4e69-add7-4ee80abdf5f5",
                        "b31bdb6a-7460-40e3-b130-45ac1131f4cd",
                    )
                    .replace("A descoberta", "The discovery")
                    .replace("pt-br", "en"),
            ),
        )

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals(
            "https://mangadex.org/chapter/b31bdb6a-7460-40e3-b130-45ac1131f4cd",
            page.chapters.first().url,
        )
    }

    @Test
    fun rejectsFeedItemsThatDoNotBelongToTheRequestedManga() {
        val chapters = fixture("chapters.json")
            .replace(
                "6b958848-c885-4735-9201-12ee77abcb3c",
                "00000000-0000-4000-8000-000000000000",
            )
        val result = parser.parse(document(chaptersJson = chapters))

        assertTrue(result is SiteParseResult.RequiresConfiguration)
        val preview = (result as SiteParseResult.RequiresConfiguration).preview
        assertFalse(preview?.isLatestChapterKnown == true)
        assertTrue(preview?.chapters.isNullOrEmpty())
    }

    @Test
    fun recognizesOnlyMangaDexTitleAndChapterRoutes() {
        assertTrue(
            MangaDexParser.routeFor(
                "https://mangadex.org/title/6b958848-c885-4735-9201-12ee77abcb3c/example",
            ) != null,
        )
        assertTrue(
            MangaDexParser.routeFor(
                "https://mangadex.org/chapter/a0a2de9b-93f5-4e69-add7-4ee80abdf5f5",
            ) != null,
        )
        assertEquals(
            null,
            MangaDexParser.routeFor(
                "https://mangadex.org.example.test/title/6b958848-c885-4735-9201-12ee77abcb3c",
            ),
        )
    }

    private fun document(
        preferredLanguage: String = "pt-br",
        chaptersJson: String = fixture("chapters.json"),
        requestedUrl: String =
            "https://mangadex.org/chapter/a0a2de9b-93f5-4e69-add7-4ee80abdf5f5",
        requestedChapterJson: String? =
            fixture("requested-chapter.json"),
    ) = ParserDocument(
        pageUrl = "https://mangadex.org/title/6b958848-c885-4735-9201-12ee77abcb3c",
        contentType = "application/json",
        html = "",
        requestedUrl = requestedUrl,
        supplementalData = buildMap {
            put(
                MangaDexParser.MANGA_ID_KEY,
                "6b958848-c885-4735-9201-12ee77abcb3c",
            )
            put(MangaDexParser.PREFERRED_LANGUAGE_KEY, preferredLanguage)
            put(MangaDexParser.MANGA_RESPONSE_KEY, fixture("manga.json"))
            put(MangaDexParser.CHAPTERS_RESPONSE_KEY, chaptersJson)
            requestedChapterJson?.let { put(MangaDexParser.CHAPTER_RESPONSE_KEY, it) }
        },
    )

    private fun fixture(name: String): String =
        requireNotNull(javaClass.getResource("/fixtures/mangadex/$name")) {
            "Missing MangaDex parser fixture: $name"
        }.readText()
}
