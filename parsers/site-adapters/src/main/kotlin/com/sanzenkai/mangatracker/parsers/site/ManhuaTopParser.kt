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
import org.jsoup.Jsoup

class ManhuaTopParser : SiteParser {
    override val id: String = "manhuatop-public-chapters"

    override fun match(document: ParserDocument): ParserMatch? {
        val route = routeFor(document.requestedUrl) ?: routeFor(document.pageUrl) ?: return null
        if (route.host !in SUPPORTED_HOSTS) return null
        return ParserMatch(
            confidence = 100,
            evidence = localizedMessage(
                "ManhuaTop exposes a public paginated chapter list.",
                "O ManhuaTop disponibiliza uma lista pública e paginada de capítulos.",
            ),
        )
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val route = routeFor(document.requestedUrl) ?: routeFor(document.pageUrl)
            ?: return unavailableForMissingRoute()
        if (route.host !in SUPPORTED_HOSTS) {
            return unavailableForMissingRoute()
        }

        val metadata = try {
            PageMetadataExtractor.extract(document)
        } catch (_: IllegalArgumentException) {
            return invalidPage()
        }
        val html = try {
            Jsoup.parse(document.html, document.pageUrl)
        } catch (_: IllegalArgumentException) {
            return invalidPage()
        }
        val title = html.selectFirst("h1")?.text()?.trim()?.takeIf(String::isNotEmpty)
            ?: html.selectFirst("meta[property=og:title]")?.attr("content")
                ?.trim()?.takeIf(String::isNotEmpty)?.stripChapterSuffix()
            ?: metadata.title
        val coverUrl = metadata.originalCoverUrl
            ?.let { PageMetadataExtractor.resolveHttpUrl(it, document.pageUrl) }
            ?.takeIf { DomainNormalizer.normalizedHostFromUrl(it) in COVER_HOSTS }
        val requestedChapter = chapterFromUrl(document.requestedUrl)
            ?: chapterFromUrl(document.pageUrl)
        val basePage = metadata.copy(
            title = title,
            originalCoverUrl = coverUrl,
            seriesUrl = seriesUrlFor(document.pageUrl, route.slug),
            currentChapter = requestedChapter ?: metadata.currentChapter,
            chapters = emptyList(),
            isChapterListComplete = false,
            isLatestChapterKnown = false,
        )
        val response = document.supplementalData[CHAPTERS_RESPONSE_KEY]
            ?: return unavailable(
                basePage,
                document.supplementalData[CHAPTERS_FAILURE_KEY],
            )
        val root = try {
            JSONObject(response)
        } catch (_: JSONException) {
            return unavailable(
                basePage,
                localizedMessage(
                    "The public chapter endpoint returned invalid JSON.",
                    "O endpoint público de capítulos retornou um JSON inválido.",
                ),
            )
        }
        val items = root.optJSONArray("items")
            ?.takeIf { it.length() in 1..MAX_CHAPTERS_PER_RESPONSE }
            ?: return unavailable(
                basePage,
                localizedMessage(
                    "The public chapter endpoint returned no chapters or exceeded the request limit.",
                    "O endpoint público não retornou capítulos ou excedeu o limite da solicitação.",
                ),
            )
        val chapters = parseChapters(items, route.slug)
            ?: return unavailable(
                basePage,
                localizedMessage(
                    "The chapter list contains invalid, mismatched, or out-of-order entries.",
                    "A lista contém capítulos inválidos, incompatíveis ou fora de ordem.",
                ),
            )
        val mangaId = items.optJSONObject(0)?.readString("mangaId")
        val hasMore = root.optBoolean("hasMore", true)
        val total = root.opt("total") as? Number
        val declaredTotal = total?.toInt() ?: 0
        val currentChapter = requestedChapter?.let { requested ->
            chapters.firstOrNull { it.url == requested.url }
        } ?: chapters.first()
        val parsedPage = basePage.copy(
            currentChapter = currentChapter,
            chapters = chapters,
            isChapterListComplete =
                !hasMore && (declaredTotal <= 0 || chapters.size >= declaredTotal),
            isLatestChapterKnown = true,
            metadata = basePage.metadata + buildMap {
                mangaId?.let { put("manhuatop:manga_id", it) }
                put("manhuatop:returned_chapters", chapters.size.toString())
                total?.let { put("manhuatop:total", it.toString()) }
            },
            warnings = emptyList(),
        )
        return SiteParseResult.Success(parsedPage)
    }

    private fun parseChapters(items: JSONArray, slug: String): List<ParsedChapter>? {
        val chapters = ArrayList<ParsedChapter>(items.length())
        val ids = mutableSetOf<Long>()
        val urls = mutableSetOf<String>()
        var previous: BigDecimal? = null
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: return null
            val id = item.readString("id")?.toLongOrNull()?.takeIf { it > 0L } ?: return null
            if (!ids.add(id)) return null
            val mangaId = item.readString("mangaId")
                ?.toLongOrNull()?.takeIf { it > 0L } ?: return null
            val title = item.readString("title") ?: return null
            val number = chapterNumber(title)
                ?: item.readString("slug")?.let(::chapterNumberFromSlug)
                ?: return null
            if (previous != null && previous < number) return null
            previous = number
            val path = item.readString("path") ?: return null
            val url = resolveChapterUrl(path, slug, number)
                ?.takeIf { urls.add(it) }
                ?: return null
            chapters += ParsedChapter(
                sourceKey = "manhuatop:$mangaId:$id",
                label = title,
                url = url,
                publishedAtEpochMillis = item.readString("date")
                    ?.let(PageMetadataExtractor::parseEpochMillis),
            )
        }
        return chapters
    }

    private fun resolveChapterUrl(path: String, slug: String, number: BigDecimal): String? = try {
        val uri = URI("https://manhuatop.org$path")
        val match = CHAPTER_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty()) ?: return null
        val urlNumber = chapterNumberFromSlug(match.groupValues[2])
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            DomainNormalizer.normalizedHostFromUrl(uri.toASCIIString()) !in SUPPORTED_HOSTS ||
            uri.rawUserInfo != null ||
            !match.groupValues[1].equals(slug, ignoreCase = true) ||
            urlNumber != number
        ) {
            null
        } else {
            uri.toASCIIString()
        }
    } catch (_: URISyntaxException) {
        null
    }

    private fun chapterFromUrl(rawUrl: String): ParsedChapter? = try {
        val uri = URI(rawUrl)
        val match = CHAPTER_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty()) ?: return null
        val number = chapterNumberFromSlug(match.groupValues[2]) ?: return null
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl)
        if (host !in SUPPORTED_HOSTS ||
            uri.scheme !in setOf("http", "https") ||
            uri.rawUserInfo != null
        ) {
            null
        } else {
            ParsedChapter(
                sourceKey = "manhuatop:url:${uri.rawPath}",
                label = localizedMessage(
                    "Chapter ${number.toPlainString()}",
                    "Capítulo ${number.toPlainString()}",
                ),
                url = uri.toASCIIString(),
                publishedAtEpochMillis = null,
            )
        }
    } catch (_: URISyntaxException) {
        null
    }

    private fun unavailable(page: ParsedSitePage, reason: String?): SiteParseResult =
        SiteParseResult.RequiresConfiguration(
            reason = reason ?: localizedMessage(
                "The ManhuaTop chapter list is dynamically loaded and could not be verified.",
                "A lista de capítulos do ManhuaTop é carregada dinamicamente e não pôde ser validada.",
            ),
            preview = page,
            issue = SiteParseIssue.UNSUPPORTED_DYNAMIC_CONTENT,
        )

    private fun unavailableForMissingRoute() = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            "The ManhuaTop manga or chapter URL could not be recognized.",
            "Não foi possível reconhecer o endereço do mangá ou capítulo do ManhuaTop.",
        ),
        issue = SiteParseIssue.NO_MATCH,
    )

    private fun invalidPage() = SiteParseResult.Failure(
        reason = localizedMessage(
            "The ManhuaTop page is invalid or exceeds the parsing size limit.",
            "A página do ManhuaTop é inválida ou excede o limite de análise.",
        ),
        issue = SiteParseIssue.INVALID_HTML,
    )

    private fun routeFor(rawUrl: String): MangaRoute? = try {
        val uri = URI(rawUrl)
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
        if (host !in SUPPORTED_HOSTS ||
            uri.scheme !in setOf("http", "https") ||
            uri.rawUserInfo != null
        ) {
            null
        } else {
            val slug = SERIES_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)
                ?: CHAPTER_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)
                ?: return null
            MangaRoute(host, slug.lowercase(Locale.ROOT))
        }
    } catch (_: URISyntaxException) {
        null
    }

    private fun seriesUrlFor(pageUrl: String, slug: String): String? = try {
        val uri = URI(pageUrl)
        URI(uri.scheme, null, uri.host, uri.port, "/manhua/$slug/", null, null).toASCIIString()
    } catch (_: URISyntaxException) {
        null
    }

    private fun JSONObject.readString(key: String): String? =
        when (val value = opt(key)) {
            is String -> value.trim().takeIf(String::isNotEmpty)
            is Number -> value.toString()
            else -> null
        }

    private data class MangaRoute(val host: String, val slug: String)

    companion object {
        const val CHAPTERS_RESPONSE_KEY = "manhuatop:chapters"
        const val CHAPTERS_FAILURE_KEY = "manhuatop:chapters_error"
        const val MAX_CHAPTERS_PER_RESPONSE = 1000

        private val SUPPORTED_HOSTS = setOf("manhuatop.org", "www.manhuatop.org")
        private val COVER_HOSTS = setOf("cache.manhuatop.org", "manhuatop.org", "www.manhuatop.org")
        private val SERIES_PATH_PATTERN = Regex("""(?i)^/manhua/([a-z0-9-]+)/?$""")
        private val CHAPTER_PATH_PATTERN =
            Regex("""(?i)^/manhua/([a-z0-9-]+)/chapter-([a-z0-9.-]+)/?$""")

        private fun chapterNumber(value: String): BigDecimal? {
            val match = Regex("""(?i)\bchapter\s+([0-9]+(?:[.-][0-9]+)?)\b""").find(value)
                ?: return null
            return match.groupValues[1].replace('-', '.').toBigDecimalOrNull()?.stripTrailingZeros()
        }

        private fun chapterNumberFromSlug(value: String): BigDecimal? =
            value.trim().replace('-', '.').toBigDecimalOrNull()?.stripTrailingZeros()

        private fun String.stripChapterSuffix(): String =
            replace(Regex("""(?i)\s*[—-]\s*Chapter\s+[0-9]+.*$"""), "").trim()
    }
}
