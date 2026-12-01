package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.parser.api.ParsedChapter
import com.sanzenkai.mangatracker.core.parser.api.ParsedSitePage
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.ParserMatch
import com.sanzenkai.mangatracker.core.parser.api.SiteParseIssue
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.core.parser.api.SiteParser
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.core.parser.engine.PageMetadataExtractor
import java.math.BigDecimal
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class MangaDexParser : SiteParser {
    override val id: String = "mangadex-api"

    override fun match(document: ParserDocument): ParserMatch? {
        routeFor(document.requestedUrl) ?: routeFor(document.pageUrl) ?: return null
        return ParserMatch(
            confidence = 100,
            evidence = localizedMessage(
                "The link belongs to MangaDex and can be resolved through its public API.",
                "O link é do MangaDex e pode ser consultado pela API pública do site.",
            ),
        )
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val route = routeFor(document.requestedUrl) ?: routeFor(document.pageUrl)
            ?: return SiteParseResult.Failure(
                reason = localizedMessage("This is not a MangaDex link.", "Este não é um link do MangaDex."),
                issue = SiteParseIssue.NO_MATCH,
            )
        val mangaId = document.supplementalData[MANGA_ID_KEY]
            ?.takeIf(UUID_PATTERN::matches)
            ?: return incomplete("The MangaDex manga could not be identified.")
        if (route.type == EntityType.MANGA && route.id != mangaId) {
            return incomplete("The MangaDex response did not match the requested manga.")
        }

        val preferredLanguage = document.supplementalData[PREFERRED_LANGUAGE_KEY]
            ?.takeIf { it in SUPPORTED_LANGUAGES }
            ?: DEFAULT_LANGUAGE
        val mangaResponse = document.supplementalData[MANGA_RESPONSE_KEY]
            ?: return incomplete("MangaDex did not provide manga details.")
        val manga = try {
            parseManga(mangaResponse, mangaId, preferredLanguage)
        } catch (_: JSONException) {
            null
        } ?: return incomplete("MangaDex returned invalid manga details.")

        val requestedChapter = if (route.type == EntityType.CHAPTER) {
            val response = document.supplementalData[CHAPTER_RESPONSE_KEY]
                ?: return incomplete("MangaDex did not provide the requested chapter.", manga.preview(mangaId, route.host))
            try {
                parseRequestedChapter(response, route.id, mangaId, document.requestedUrl)
            } catch (_: JSONException) {
                null
            } ?: return incomplete("MangaDex returned invalid requested chapter details.", manga.preview(mangaId, route.host))
        } else {
            null
        }
        val feedResponse = document.supplementalData[CHAPTERS_RESPONSE_KEY]
            ?: return incomplete("MangaDex did not provide recent chapters.", manga.preview(mangaId, route.host))
        val parsedFeed = try {
            parseFeed(feedResponse, mangaId, preferredLanguage, route.host, requestedChapter)
        } catch (_: JSONException) {
            null
        } ?: return incomplete("MangaDex returned an invalid recent chapter list.", manga.preview(mangaId, route.host))

        if (parsedFeed.chapters.isEmpty() || parsedFeed.hasUnclassifiedEntries) {
            return incomplete(
                "The MangaDex response did not establish a reliable recent chapter window.",
                manga.preview(mangaId, route.host, parsedFeed.chapters),
            )
        }
        return SiteParseResult.Success(
            manga.preview(
                mangaId = mangaId,
                webHost = route.host,
                chapters = parsedFeed.chapters,
                currentChapter = parsedFeed.chapters.first(),
                isLatestChapterKnown = true,
            ),
        )
    }

    private fun parseManga(
        rawJson: String,
        expectedMangaId: String,
        preferredLanguage: String,
    ): MangaMetadata? {
        val root = JSONObject(rawJson)
        val data = root.optJSONObject("data") ?: return null
        if (root.optString("result") != "ok" ||
            root.optString("response") != "entity" ||
            data.optString("type") != "manga" ||
            data.optString("id") != expectedMangaId
        ) {
            return null
        }
        val attributes = data.optJSONObject("attributes") ?: return null
        val title = localizedTitle(attributes, preferredLanguage) ?: return null
        val coverUrl = coverUrl(data.optJSONArray("relationships"), expectedMangaId)
        return MangaMetadata(title, coverUrl)
    }

    private fun parseFeed(
        rawJson: String,
        mangaId: String,
        preferredLanguage: String,
        webHost: String,
        requestedChapter: MangaDexChapter?,
    ): ParsedFeed? {
        val root = JSONObject(rawJson)
        if (root.optString("result") != "ok" || root.optString("response") != "collection") {
            return null
        }
        val entries = root.optJSONArray("data") ?: return null
        if (entries.length() !in 1..MAX_FEED_ENTRIES) return null

        val chapters = mutableListOf<MangaDexChapter>()
        var hasUnclassifiedEntries = false
        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index)
            val chapter = entry?.let { parseChapter(it, mangaId) }
            if (chapter == null) {
                hasUnclassifiedEntries = true
            } else {
                chapters += chapter
            }
        }
        if (chapters.size != entries.length()) {
            return ParsedFeed(emptyList(), hasUnclassifiedEntries = true)
        }

        val numbersInResponseOrder = chapters.map(MangaDexChapter::number)
        if (numbersInResponseOrder.zipWithNext().any { (first, second) -> first < second }) {
            return ParsedFeed(emptyList(), hasUnclassifiedEntries = true)
        }

        val preferredChapters = chapters
            .groupBy { it.number.stripTrailingZeros().toPlainString() }
            .values
            .map { translations ->
                val requestedMatch = requestedChapter?.takeIf { requested ->
                    requested.number.compareTo(translations.first().number) == 0
                }
                requestedMatch ?: translations.sortedWith(
                    compareByDescending<MangaDexChapter> { it.language == preferredLanguage }
                        .thenByDescending { it.publishedAtEpochMillis ?: Long.MIN_VALUE }
                        .thenBy(MangaDexChapter::id),
                ).first()
            }
            .sortedByDescending(MangaDexChapter::number)
            .map { chapter ->
                val chapterLabel = localizedMessage(
                    "Chapter ${chapter.numberText}",
                    "Capítulo ${chapter.numberText}",
                )
                val label = chapter.title?.let { "$it — $chapterLabel" } ?: chapterLabel
                ParsedChapter(
                    sourceKey = "mangadex:${chapter.id}",
                    label = label,
                    url = chapter.sourceUrl ?: "https://$webHost/chapter/${chapter.id}",
                    publishedAtEpochMillis = chapter.publishedAtEpochMillis,
                )
            }
        return ParsedFeed(preferredChapters, hasUnclassifiedEntries = false)
    }

    private fun parseRequestedChapter(
        rawJson: String,
        expectedChapterId: String,
        mangaId: String,
        requestedUrl: String,
    ): MangaDexChapter? {
        val root = JSONObject(rawJson)
        val entry = root.optJSONObject("data") ?: return null
        if (root.optString("result") != "ok" ||
            root.optString("response") != "entity" ||
            entry.optString("id") != expectedChapterId ||
            entry.optString("type") != "chapter"
        ) {
            return null
        }
        return parseChapter(
            entry = entry,
            mangaId = mangaId,
            allowUnsupportedLanguage = true,
            sourceUrl = requestedUrl,
        )
    }

    private fun parseChapter(
        entry: JSONObject,
        mangaId: String,
        allowUnsupportedLanguage: Boolean = false,
        sourceUrl: String? = null,
    ): MangaDexChapter? {
        if (entry.optString("type") != "chapter" ||
            !UUID_PATTERN.matches(entry.optString("id"))
        ) {
            return null
        }
        val attributes = entry.optJSONObject("attributes") ?: return null
        if (attributes.optBoolean("isUnavailable", false)) return null
        val chapterValue = attributes.opt("chapter")
            ?.takeUnless { it === JSONObject.NULL }
            ?.toString()
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return null
        val number = chapterValue.toBigDecimalOrNull() ?: return null
        val language = attributes.optString("translatedLanguage")
            .lowercase(Locale.ROOT)
            .takeIf {
                it.isNotBlank() &&
                    (allowUnsupportedLanguage || it in SUPPORTED_LANGUAGES)
            }
            ?: return null
        val hasMatchingManga = entry.optJSONArray("relationships")
            ?.let { relationships ->
                (0 until relationships.length()).any { index ->
                    val relationship = relationships.optJSONObject(index)
                    relationship?.optString("type") == "manga" &&
                        relationship.optString("id") == mangaId
                }
            } == true
        if (!hasMatchingManga) return null

        return MangaDexChapter(
            id = entry.optString("id"),
            number = number,
            numberText = chapterValue,
            title = attributes.optString("title")
                .trim()
                .takeIf { it.isNotEmpty() && it != "null" },
            language = language,
            publishedAtEpochMillis = attributes.optString("publishAt")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let(PageMetadataExtractor::parseEpochMillis),
            sourceUrl = sourceUrl,
        )
    }

    private fun localizedTitle(attributes: JSONObject, preferredLanguage: String): String? {
        val titles = attributes.optJSONObject("title")
        val alternatives = attributes.optJSONArray("altTitles") ?: JSONArray()
        val languages = listOf(preferredLanguage, "en", "pt-br", "ja-ro").distinct()
        languages.forEach { language ->
            titles?.optString(language)
                ?.trim()
                ?.takeIf { it.isNotEmpty() && it != "null" }
                ?.let { return it }
            for (index in 0 until alternatives.length()) {
                val value = alternatives.optJSONObject(index)
                    ?.optString(language)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && it != "null" }
                if (value != null) return value
            }
        }
        return titles?.keys()?.asSequence()
            ?.mapNotNull { titles.optString(it).trim().takeIf(String::isNotEmpty) }
            ?.firstOrNull()
    }

    private fun coverUrl(relationships: JSONArray?, mangaId: String): String? {
        relationships ?: return null
        for (index in 0 until relationships.length()) {
            val relationship = relationships.optJSONObject(index) ?: continue
            if (relationship.optString("type") != "cover_art" ||
                !UUID_PATTERN.matches(relationship.optString("id"))
            ) {
                continue
            }
            val fileName = relationship.optJSONObject("attributes")
                ?.optString("fileName")
                ?.takeIf(::isSafeFileName)
                ?: continue
            return "$MANGADEX_COVER_ROOT/$mangaId/$fileName.256.jpg"
        }
        return null
    }

    private fun isSafeFileName(value: String): Boolean =
        value.isNotBlank() &&
            value !in setOf(".", "..") &&
            value.length <= MAX_COVER_FILE_NAME_LENGTH &&
            value.all { it.isLetterOrDigit() || it in "._-" }

    private fun MangaMetadata.preview(
        mangaId: String,
        webHost: String,
        chapters: List<ParsedChapter> = emptyList(),
        currentChapter: ParsedChapter? = null,
        isLatestChapterKnown: Boolean = false,
    ) = ParsedSitePage(
        title = title,
        originalCoverUrl = coverUrl,
        seriesUrl = "https://$webHost/title/$mangaId",
        currentChapter = currentChapter,
        chapters = chapters,
        isChapterListComplete = false,
        metadata = mapOf("mangadex:manga-id" to mangaId),
        isLatestChapterKnown = isLatestChapterKnown,
    )

    private fun incomplete(
        english: String,
        preview: ParsedSitePage? = null,
    ) = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            english,
            when (english) {
                "The MangaDex manga could not be identified." ->
                    "Não foi possível identificar o mangá no MangaDex."
                "The MangaDex response did not match the requested manga." ->
                    "A resposta do MangaDex não corresponde ao mangá solicitado."
                "MangaDex did not provide manga details." ->
                    "O MangaDex não forneceu os dados do mangá."
                "MangaDex returned invalid manga details." ->
                    "O MangaDex retornou dados inválidos do mangá."
                "MangaDex did not provide recent chapters." ->
                    "O MangaDex não forneceu capítulos recentes."
                "MangaDex returned an invalid recent chapter list." ->
                    "O MangaDex retornou uma lista de capítulos recentes inválida."
                else ->
                    "A resposta do MangaDex não confirmou uma janela confiável de capítulos recentes."
            },
        ),
        preview = preview,
        issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
    )

    data class Route(
        val type: EntityType,
        val id: String,
        val host: String,
    )

    enum class EntityType {
        MANGA,
        CHAPTER,
    }

    private data class MangaMetadata(
        val title: String,
        val coverUrl: String?,
    )

    private data class MangaDexChapter(
        val id: String,
        val number: BigDecimal,
        val numberText: String,
        val title: String?,
        val language: String,
        val publishedAtEpochMillis: Long?,
        val sourceUrl: String? = null,
    )

    private data class ParsedFeed(
        val chapters: List<ParsedChapter>,
        val hasUnclassifiedEntries: Boolean,
    )

    companion object {
        const val MANGA_ID_KEY = "mangadex:manga-id"
        const val PREFERRED_LANGUAGE_KEY = "mangadex:preferred-language"
        const val CHAPTER_RESPONSE_KEY = "mangadex:chapter-response"
        const val MANGA_RESPONSE_KEY = "mangadex:manga-response"
        const val CHAPTERS_RESPONSE_KEY = "mangadex:chapters-response"

        const val API_ROOT = "https://api.mangadex.org"
        const val MANGADEX_WEB_ROOT = "https://mangadex.org"
        private const val MANGADEX_COVER_ROOT = "https://uploads.mangadex.org/covers"
        private const val MAX_FEED_ENTRIES = 100
        private const val MAX_COVER_FILE_NAME_LENGTH = 128
        private const val DEFAULT_LANGUAGE = "en"
        private val SUPPORTED_LANGUAGES = setOf("en", "pt-br")
        private val SUPPORTED_HOSTS = setOf("mangadex.org", "www.mangadex.org")
        private val UUID_PATTERN =
            Regex("""(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}""")
        private val ROUTE_PATTERN =
            Regex("""(?i)^/(title|chapter)/([0-9a-f-]{36})(?:/[^/]+)?/?$""")

        fun routeFor(rawUrl: String): Route? {
            val uri = try {
                URI(rawUrl.trim())
            } catch (_: URISyntaxException) {
                return null
            }
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
            val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
            if (scheme !in setOf("http", "https") ||
                host !in SUPPORTED_HOSTS ||
                uri.rawUserInfo != null ||
                (uri.port != -1 && uri.port != if (scheme == "https") 443 else 80)
            ) {
                return null
            }
            val match = ROUTE_PATTERN.matchEntire(uri.rawPath.orEmpty()) ?: return null
            val id = match.groupValues[2].lowercase(Locale.ROOT)
            if (!UUID_PATTERN.matches(id)) return null
            return Route(
                type = if (match.groupValues[1].equals("title", ignoreCase = true)) {
                    EntityType.MANGA
                } else {
                    EntityType.CHAPTER
                },
                id = id,
                host = host,
            )
        }
    }
}
