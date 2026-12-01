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

class ComizyParser : SiteParser {
    override val id: String = "comizy-static-chapters"

    override fun match(document: ParserDocument): ParserMatch? {
        routeFor(document.requestedUrl) ?: routeFor(document.pageUrl) ?: return null
        return ParserMatch(
            confidence = 100,
            evidence = localizedMessage(
                "Comizy provides a public series page with a recent chapter list.",
                "O Comizy disponibiliza uma página pública da série com capítulos recentes.",
            ),
        )
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val requestedRoute = routeFor(document.requestedUrl)
            ?: routeFor(document.pageUrl)
            ?: return unavailableForMissingRoute()
        val pageRoute = routeFor(document.pageUrl)
            ?.takeIf { !it.isChapter && it.host == requestedRoute.host && it.slug == requestedRoute.slug }
            ?: return incomplete(
                english = "Comizy did not provide the requested series page.",
                portugueseBrazilian = "O Comizy não forneceu a página solicitada da série.",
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
        val title = html.selectFirst("main h1, h1")?.text()?.trim()?.takeIf(String::isNotEmpty)
            ?: return incomplete(
                english = "Comizy did not provide a series title.",
                portugueseBrazilian = "O Comizy não forneceu o título da série.",
            )
        val basePage = metadata.copy(
            title = title,
            originalCoverUrl = metadata.originalCoverUrl
                ?.let { PageMetadataExtractor.resolveHttpUrl(it, document.pageUrl) }
                ?.takeIf { isHttpsOnComizyHost(it) },
            seriesUrl = seriesUrl(pageRoute),
            chapters = emptyList(),
            currentChapter = null,
            isChapterListComplete = false,
            isLatestChapterKnown = false,
        )
        val chapters = parseChapters(html, pageRoute)
            ?: return incomplete(
                english = "Comizy's recent chapter list was missing or could not be verified.",
                portugueseBrazilian =
                    "A lista recente de capítulos do Comizy estava ausente ou não pôde ser validada.",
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
                metadata = basePage.metadata + ("comizy:window_size" to chapters.size.toString()),
            ),
        )
    }

    private fun parseChapters(
        html: org.jsoup.nodes.Document,
        route: MangaRoute,
    ): List<ChapterEntry>? {
        val chapters = mutableListOf<ChapterEntry>()
        val seenUrls = mutableSetOf<String>()
        val seenNumbers = mutableListOf<BigDecimal>()
        for (anchor in html.select("main a[href]")) {
            val href = anchor.attr("href").trim()
            val resolvedUrl = PageMetadataExtractor.resolveHttpUrl(href, route.pageUrl)
                ?: continue
            val chapterRoute = routeFor(resolvedUrl)
                ?.takeIf { it.isChapter && it.host == route.host && it.slug == route.slug }
                ?: continue
            val numberFromUrl = chapterRoute.chapterNumber ?: return null
            val label = anchor.text().trim().ifEmpty { anchor.attr("title").trim() }
            val numberFromLabel = chapterNumberFromLabel(label)
                ?: if (label.equals("Start Reading", ignoreCase = true)) continue else return null
            if (numberFromLabel.compareTo(numberFromUrl) != 0) return null
            if (!seenUrls.add(resolvedUrl) || seenNumbers.any { it.compareTo(numberFromUrl) == 0 }) {
                return null
            }
            if (chapters.isNotEmpty() && seenNumbers.last() <= numberFromUrl) return null
            seenNumbers += numberFromUrl
            chapters += ChapterEntry(
                number = numberFromUrl,
                chapter = ParsedChapter(
                    sourceKey = "comizy:${route.slug}:${numberFromUrl.stripTrailingZeros().toPlainString()}",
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
        "https://${route.host}/${route.slug}"

    private fun isHttpsOnComizyHost(rawUrl: String): Boolean = try {
        val uri = URI(rawUrl)
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.rawUserInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            host != null &&
            (host == "comizy.io" || host.endsWith(".comizy.io"))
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
            val pathMatch = PATH_PATTERN.matchEntire(uri.rawPath.orEmpty()) ?: return null
            val chapterNumber = pathMatch.groupValues[2]
                .takeIf(String::isNotEmpty)
                ?.replace('-', '.')
                ?.toBigDecimalOrNull()
                ?.stripTrailingZeros()
            if (pathMatch.groupValues[2].isNotEmpty() && chapterNumber == null) return null
            MangaRoute(
                host = host,
                slug = pathMatch.groupValues[1].lowercase(Locale.ROOT),
                chapterNumber = chapterNumber,
            )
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
            "The Comizy manga or chapter URL could not be recognized.",
            "Não foi possível reconhecer o endereço do mangá ou capítulo do Comizy.",
        ),
        issue = SiteParseIssue.NO_MATCH,
    )

    private fun invalidPage() = SiteParseResult.Failure(
        reason = localizedMessage(
            "The Comizy page is invalid or exceeds the parsing size limit.",
            "A página do Comizy é inválida ou excede o limite de análise.",
        ),
        issue = SiteParseIssue.INVALID_HTML,
    )

    private data class MangaRoute(
        val host: String,
        val slug: String,
        val chapterNumber: BigDecimal?,
    ) {
        val isChapter: Boolean get() = chapterNumber != null
        val pageUrl: String get() = "https://$host/$slug"
    }

    private data class ChapterEntry(
        val number: BigDecimal,
        val chapter: ParsedChapter,
    )

    private companion object {
        const val MIN_RECENT_CHAPTERS = 3
        const val MAX_RECENT_CHAPTERS = 100
        val SUPPORTED_HOSTS = setOf("comizy.io", "www.comizy.io")
        val PATH_PATTERN = Regex(
            """(?i)^/([a-z0-9]+(?:-[a-z0-9]+)*)(?:/chapter-([0-9]+(?:[.-][0-9]+)?))?/?$""",
        )
        val CHAPTER_LABEL_PATTERN =
            Regex("""(?i)\bchapter\s*#?\s*([0-9]+(?:[.-][0-9]+)?)\b""")
    }
}
