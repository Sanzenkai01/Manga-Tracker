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
import org.jsoup.Jsoup

class MangaPillParser : SiteParser {
    override val id: String = "mangapill-static-chapters"

    override fun match(document: ParserDocument): ParserMatch? {
        routeFor(document.requestedUrl) ?: routeFor(document.pageUrl) ?: return null
        return ParserMatch(
            confidence = 100,
            evidence = localizedMessage(
                "MangaPill provides a public series page with a recent chapter list.",
                "O MangaPill disponibiliza uma página pública da série com capítulos recentes.",
            ),
        )
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val requestedRoute = routeFor(document.requestedUrl)
            ?: routeFor(document.pageUrl)
            ?: return unavailableForMissingRoute()
        val pageRoute = routeFor(document.pageUrl)
            ?.takeIf {
                it.isSeries &&
                    it.host == requestedRoute.host &&
                    it.mangaId == requestedRoute.mangaId &&
                    it.slug == requestedRoute.slug
            }
            ?: return incomplete(
                english = "MangaPill did not provide the requested series page.",
                portugueseBrazilian = "O MangaPill não forneceu a página solicitada da série.",
            )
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
            ?: return incomplete(
                english = "MangaPill did not provide a series title.",
                portugueseBrazilian = "O MangaPill não forneceu o título da série.",
            )
        val basePage = metadata.copy(
            title = title,
            originalCoverUrl = metadata.originalCoverUrl
                ?.let { PageMetadataExtractor.resolveHttpUrl(it, document.pageUrl) }
                ?.takeIf(::isValidCoverUrl),
            seriesUrl = seriesUrl(pageRoute),
            chapters = emptyList(),
            currentChapter = null,
            isChapterListComplete = false,
            isLatestChapterKnown = false,
        )
        val chapters = parseChapters(html, pageRoute)
            ?: return incomplete(
                english = "MangaPill's recent chapter list was missing or could not be verified.",
                portugueseBrazilian =
                    "A lista recente de capítulos do MangaPill estava ausente ou não pôde ser validada.",
                preview = basePage,
            )
        val currentChapter = requestedRoute.chapterNumber?.let { requestedNumber ->
            chapters.firstOrNull { it.number.compareTo(requestedNumber) == 0 }?.chapter
        } ?: chapters.first().chapter
        return SiteParseResult.Success(
            basePage.copy(
                currentChapter = currentChapter,
                chapters = chapters.map(ChapterEntry::chapter),
                isLatestChapterKnown = true,
                metadata = basePage.metadata + ("mangapill:window_size" to chapters.size.toString()),
            ),
        )
    }

    private fun parseChapters(
        html: org.jsoup.nodes.Document,
        route: MangaRoute,
    ): List<ChapterEntry>? {
        val chapters = mutableListOf<ChapterEntry>()
        val seenIds = mutableSetOf<String>()
        val seenNumbers = mutableListOf<BigDecimal>()
        for (anchor in html.select("#chapters a[href]")) {
            val resolvedUrl = PageMetadataExtractor.resolveHttpUrl(anchor.attr("href"), route.pageUrl)
                ?: continue
            val chapterRoute = routeFor(resolvedUrl) ?: continue
            if (!chapterRoute.isChapter ||
                chapterRoute.host != route.host ||
                chapterRoute.mangaId != route.mangaId ||
                chapterRoute.slug != route.slug
            ) {
                continue
            }
            val chapterId = chapterRoute.chapterId ?: return null
            val numberFromUrl = chapterRoute.chapterNumber ?: return null
            val label = anchor.text().trim().ifEmpty { anchor.attr("title").trim() }
            val numberFromLabel = chapterNumberFromLabel(label) ?: return null
            if (numberFromLabel.compareTo(numberFromUrl) != 0 ||
                !seenIds.add(chapterId) ||
                seenNumbers.any { it.compareTo(numberFromUrl) == 0 } ||
                (seenNumbers.isNotEmpty() && seenNumbers.last() <= numberFromUrl)
            ) {
                return null
            }
            seenNumbers += numberFromUrl
            chapters += ChapterEntry(
                number = numberFromUrl,
                chapter = ParsedChapter(
                    sourceKey = "mangapill:${route.mangaId}:$chapterId",
                    label = label,
                    url = resolvedUrl,
                    publishedAtEpochMillis = null,
                ),
            )
            if (chapters.size == MAX_RECENT_CHAPTERS) break
        }
        return chapters.takeIf { it.size >= MIN_RECENT_CHAPTERS }
    }

    private fun seriesUrl(route: MangaRoute): String =
        "https://${route.host}/manga/${route.mangaId}/${route.slug}"

    private fun isValidCoverUrl(rawUrl: String): Boolean = try {
        val uri = URI(rawUrl)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.rawUserInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            DomainNormalizer.normalizedHostFromUrl(rawUrl) in COVER_HOSTS
    } catch (_: URISyntaxException) {
        false
    }

    private fun routeFor(rawUrl: String): MangaRoute? {
        return try {
            val uri = URI(rawUrl)
            val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
            if (host !in SUPPORTED_HOSTS ||
                !uri.scheme.equals("https", ignoreCase = true) ||
                uri.rawUserInfo != null ||
                (uri.port != -1 && uri.port != 443)
            ) {
                return null
            }
            val seriesMatch = SERIES_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty())
            if (seriesMatch != null) {
                return MangaRoute(
                    host = host,
                    mangaId = seriesMatch.groupValues[1],
                    slug = seriesMatch.groupValues[2].lowercase(Locale.ROOT),
                )
            }
            val chapterMatch = CHAPTER_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty()) ?: return null
            val chapterNumber = chapterMatch.groupValues[4]
                .replace('-', '.')
                .toBigDecimalOrNull()
                ?.stripTrailingZeros()
                ?: return null
            MangaRoute(
                host = host,
                mangaId = chapterMatch.groupValues[1],
                slug = chapterMatch.groupValues[3]
                    .removeSuffix("-chapter-${chapterMatch.groupValues[4]}")
                    .lowercase(Locale.ROOT),
                chapterId = chapterMatch.groupValues[2],
                chapterNumber = chapterNumber,
            ).takeIf { it.slug.isNotEmpty() }
        } catch (_: URISyntaxException) {
            null
        }
    }

    private fun chapterNumberFromLabel(label: String): BigDecimal? =
        CHAPTER_LABEL_PATTERN.find(label)
            ?.groupValues
            ?.get(1)
            ?.replace('-', '.')
            ?.toBigDecimalOrNull()
            ?.stripTrailingZeros()

    private fun incomplete(
        english: String,
        portugueseBrazilian: String,
        preview: ParsedSitePage? = null,
    ) = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(english, portugueseBrazilian),
        preview = preview,
        issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
    )

    private fun unavailableForMissingRoute() = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            "The MangaPill manga or chapter URL could not be recognized.",
            "Não foi possível reconhecer o endereço do mangá ou capítulo do MangaPill.",
        ),
        issue = SiteParseIssue.NO_MATCH,
    )

    private fun invalidPage() = SiteParseResult.Failure(
        reason = localizedMessage(
            "The MangaPill page is invalid or exceeds the parsing size limit.",
            "A página do MangaPill é inválida ou excede o limite de análise.",
        ),
        issue = SiteParseIssue.INVALID_HTML,
    )

    private data class MangaRoute(
        val host: String,
        val mangaId: String,
        val slug: String,
        val chapterId: String? = null,
        val chapterNumber: BigDecimal? = null,
    ) {
        val isChapter: Boolean get() = chapterId != null
        val isSeries: Boolean get() = chapterId == null
        val pageUrl: String get() = "https://$host/manga/$mangaId/$slug"
    }

    private data class ChapterEntry(
        val number: BigDecimal,
        val chapter: ParsedChapter,
    )

    private companion object {
        const val MIN_RECENT_CHAPTERS = 3
        const val MAX_RECENT_CHAPTERS = 100
        val SUPPORTED_HOSTS = setOf("mangapill.com", "www.mangapill.com")
        val COVER_HOSTS = setOf("cdn.readdetectiveconan.com")
        val SERIES_PATH_PATTERN =
            Regex("""(?i)^/manga/([0-9]+)/([a-z0-9]+(?:-[a-z0-9]+)*)/?$""")
        val CHAPTER_PATH_PATTERN = Regex(
            """(?i)^/chapters/([0-9]+)-([0-9]+)/([a-z0-9]+(?:-[a-z0-9]+)*)-chapter-([0-9]+(?:[.-][0-9]+)?)/?$""",
        )
        val CHAPTER_LABEL_PATTERN =
            Regex("""(?i)\bchapter\s*#?\s*([0-9]+(?:[.-][0-9]+)?)\b""")
    }
}
