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

class VortexScansParser : SiteParser {
    override val id: String = "vortex-scans-static-chapters"

    override fun match(document: ParserDocument): ParserMatch? {
        routeFor(document.requestedUrl) ?: routeFor(document.pageUrl) ?: return null
        return ParserMatch(
            confidence = 100,
            evidence = localizedMessage(
                "Vortex Scans provides a public series page with a recent chapter list.",
                "O Vortex Scans disponibiliza uma página pública da série com capítulos recentes.",
            ),
        )
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val route = routeFor(document.requestedUrl) ?: routeFor(document.pageUrl)
            ?: return unavailableForMissingRoute()
        val html = try {
            Jsoup.parse(document.html, document.pageUrl)
        } catch (_: IllegalArgumentException) {
            return invalidPage()
        }
        val title = html.selectFirst("h1")?.text()?.trim()?.takeIf(String::isNotEmpty)
            ?: return incomplete(titleMissing = true)
        val metadata = try {
            PageMetadataExtractor.extract(document)
        } catch (_: IllegalArgumentException) {
            return invalidPage()
        }
        val seriesUrl = "https://${route.host}/series/${route.slug}"
        val chapters = parseChapters(html, route)
            ?: return incomplete(titleMissing = false)
        val requestedEntry = route.chapterNumber?.let { requested ->
            chapters.firstOrNull { it.number.compareTo(requested) == 0 }
                ?: requested.takeIf { it <= chapters.first().number }?.let { number ->
                    ChapterEntry(
                        number = number,
                        chapter = ParsedChapter(
                            sourceKey = "vortex:${route.slug}:${number.stripTrailingZeros().toPlainString()}",
                            label = "Chapter ${number.stripTrailingZeros().toPlainString()}",
                            url = document.requestedUrl,
                            publishedAtEpochMillis = null,
                        ),
                    )
                }
        }
        val chapterWindow = (
            chapters + listOfNotNull(
                requestedEntry?.takeIf { requested ->
                    chapters.none { it.number.compareTo(requested.number) == 0 }
                },
            )
        ).sortedByDescending { it.number }
        val currentChapter = requestedEntry?.chapter ?: chapters.first().chapter
        val page = ParsedSitePage(
            title = title,
            originalCoverUrl = metadata.originalCoverUrl
                ?.let { PageMetadataExtractor.resolveHttpUrl(it, document.pageUrl) }
                ?.takeIf { isHttpsOnVortexHost(it) },
            seriesUrl = seriesUrl,
            currentChapter = currentChapter,
            chapters = chapterWindow.map(ChapterEntry::chapter),
            isChapterListComplete = false,
            isLatestChapterKnown = true,
            metadata = metadata.metadata + ("vortex:window_size" to chapters.size.toString()),
        )
        return SiteParseResult.Success(page)
    }

    private fun parseChapters(
        html: org.jsoup.nodes.Document,
        route: MangaRoute,
    ): List<ChapterEntry>? {
        val chapters = mutableListOf<ChapterEntry>()
        val seenUrls = mutableSetOf<String>()
        val seenNumbers = mutableListOf<BigDecimal>()
        for (anchor in html.select("a[href]")) {
            val label = anchor.text().trim()
            if (label.startsWith("Read Comic", ignoreCase = true)) continue
            val resolvedUrl = PageMetadataExtractor.resolveHttpUrl(
                anchor.attr("href").trim(),
                route.pageUrl,
            ) ?: continue
            val chapterRoute = routeFor(resolvedUrl)
                ?.takeIf { it.isChapter && it.host == route.host && it.slug == route.slug }
                ?: continue
            val number = chapterRoute.chapterNumber ?: continue
            val chapterLabel = CHAPTER_LABEL_PATTERN.find(label)
                ?.groupValues
                ?.get(1)
                ?.replace('-', '.')
                ?.let { "Chapter $it" }
                ?: anchor.attr("title")
                    .trim()
                    .takeIf(String::isNotEmpty)
                    ?: "Chapter ${number.stripTrailingZeros().toPlainString()}"
            if (!seenUrls.add(resolvedUrl) || seenNumbers.any { it.compareTo(number) == 0 }) {
                return null
            }
            if (chapters.isNotEmpty() && seenNumbers.last() <= number) return null
            seenNumbers += number
            chapters += ChapterEntry(
                number = number,
                chapter = ParsedChapter(
                    sourceKey = "vortex:${route.slug}:${number.stripTrailingZeros().toPlainString()}",
                    label = chapterLabel,
                    url = resolvedUrl,
                    publishedAtEpochMillis = null,
                ),
            )
            if (chapters.size == MAX_RECENT_CHAPTERS) break
        }
        return chapters.takeIf { it.size >= MIN_RECENT_CHAPTERS }
    }

    private fun routeFor(rawUrl: String): MangaRoute? {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return null
        }
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
        if (host !in SUPPORTED_HOSTS ||
            uri.scheme != "https" ||
            uri.rawUserInfo != null ||
            (uri.port != -1 && uri.port != 443)
        ) {
            return null
        }
        val match = PATH_PATTERN.matchEntire(uri.rawPath.orEmpty()) ?: return null
        val chapterNumber = match.groupValues[2]
            .takeIf(String::isNotEmpty)
            ?.replace('-', '.')
            ?.toBigDecimalOrNull()
            ?.stripTrailingZeros()
        if (match.groupValues[2].isNotEmpty() && chapterNumber == null) return null
        return MangaRoute(
            host = host,
            slug = match.groupValues[1].lowercase(Locale.ROOT),
            chapterNumber = chapterNumber,
        )
    }

    private fun isHttpsOnVortexHost(rawUrl: String): Boolean {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return false
        }
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl)
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.rawUserInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            (host == "vortexscans.org" || host?.endsWith(".vortexscans.org") == true)
    }

    private fun incomplete(titleMissing: Boolean) = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            if (titleMissing) "Vortex Scans did not provide a series title."
            else "Vortex Scans' recent chapter list was missing or could not be verified.",
            if (titleMissing) "O Vortex Scans não forneceu o título da série."
            else "A lista recente de capítulos do Vortex Scans estava ausente ou não pôde ser validada.",
        ),
        issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
    )

    private fun unavailableForMissingRoute() = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            "The Vortex Scans manga or chapter URL could not be recognized.",
            "Não foi possível reconhecer o endereço do mangá ou capítulo do Vortex Scans.",
        ),
        issue = SiteParseIssue.NO_MATCH,
    )

    private fun invalidPage() = SiteParseResult.Failure(
        reason = localizedMessage(
            "The Vortex Scans page is invalid or exceeds the parsing size limit.",
            "A página do Vortex Scans é inválida ou excede o limite de análise.",
        ),
        issue = SiteParseIssue.INVALID_HTML,
    )

    private data class MangaRoute(
        val host: String,
        val slug: String,
        val chapterNumber: BigDecimal?,
    ) {
        val isChapter: Boolean get() = chapterNumber != null
        val pageUrl: String get() = "https://$host/series/$slug"
    }

    private data class ChapterEntry(
        val number: BigDecimal,
        val chapter: ParsedChapter,
    )

    private companion object {
        const val MIN_RECENT_CHAPTERS = 3
        const val MAX_RECENT_CHAPTERS = 100
        val SUPPORTED_HOSTS = setOf("vortexscans.org", "www.vortexscans.org")
        val PATH_PATTERN = Regex(
            """(?i)^/series/([a-z0-9]+(?:-[a-z0-9]+)*)(?:/chapter-([0-9]+(?:[.-][0-9]+)?))?/?$""",
        )
        val CHAPTER_LABEL_PATTERN =
            Regex("""(?i)\bchapter\s*#?\s*([0-9]+(?:[.-][0-9]+)?)\b""")
    }
}
