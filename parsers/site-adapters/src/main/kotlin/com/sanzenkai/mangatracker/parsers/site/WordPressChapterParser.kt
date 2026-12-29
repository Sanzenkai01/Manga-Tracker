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
import org.jsoup.nodes.Element

class WordPressChapterParser(
    private val modelDomain: String? = null,
) : SiteParser {
    override val id: String = "wordpress-manga-chapter-window"

    override fun match(document: ParserDocument): ParserMatch? {
        val host = DomainNormalizer.normalizedHostFromUrl(document.requestedUrl)
            ?: DomainNormalizer.normalizedHostFromUrl(document.pageUrl)
            ?: return null
        if (!isSupportedHost(host)) return null
        if (modelDomain != null && !PageMetadataExtractor.wordpressHints(document).contains("WordPress")) {
            return null
        }
        return ParserMatch(
            confidence = 100,
            evidence = localizedMessage(
                "The supported WordPress manga page exposes a public chapter list.",
                "A página WordPress de mangá compatível expõe uma lista pública de capítulos.",
            ),
        )
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val host = DomainNormalizer.normalizedHostFromUrl(document.requestedUrl)
            ?: DomainNormalizer.normalizedHostFromUrl(document.pageUrl)
            ?: return noMatch()
        if (!isSupportedHost(host)) return noMatch()
        if (modelDomain != null &&
            (host != modelDomain ||
                !PageMetadataExtractor.wordpressHints(document).contains("WordPress"))
        ) {
            return noMatch()
        }
        val html = try {
            Jsoup.parse(document.html, document.pageUrl)
        } catch (_: IllegalArgumentException) {
            return invalidPage()
        }
        val metadata = try {
            PageMetadataExtractor.extract(document)
        } catch (_: IllegalArgumentException) {
            return invalidPage()
        }
        val title = (html.selectFirst("h1.entry-title") ?: html.selectFirst("h1"))
            ?.text()
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: metadata.title
            ?: return incomplete
        val chapters = parseChapters(html, host)
            ?: return incomplete
        val requestedNumber = chapterNumber(document.requestedUrl, host)
        val currentChapter = requestedNumber?.let { requested ->
            chapters.firstOrNull { it.number.compareTo(requested) == 0 }?.chapter
        } ?: chapters.first().chapter
        val page = ParsedSitePage(
            title = title,
            originalCoverUrl = metadata.originalCoverUrl
                ?: findSeriesCover(html, title, document.pageUrl, host),
            seriesUrl = "https://$host/",
            currentChapter = currentChapter,
            chapters = chapters.map(ChapterEntry::chapter),
            isChapterListComplete = false,
            isLatestChapterKnown = true,
            metadata = metadata.metadata + ("wordpress:window_size" to chapters.size.toString()),
        )
        return SiteParseResult.Success(page)
    }

    private fun parseChapters(
        html: org.jsoup.nodes.Document,
        host: String,
    ): List<ChapterEntry>? {
        val chapters = mutableListOf<ChapterEntry>()
        val seenUrls = mutableSetOf<String>()
        val seenNumbers = mutableListOf<BigDecimal>()
        val chapterAnchors = if (
            modelDomain != null ||
            host == "darkmagiciantransmigrate.com" ||
            host == "www.darkmagiciantransmigrate.com"
        ) {
            html.select("main .entry-content ul.su-posts-list-loop:not(.btn) a[href]")
                .ifEmpty { html.select("a[href]") }
        } else {
            html.select("a[href]")
        }
        for (anchor in chapterAnchors) {
            val label = anchor.text().trim()
            if (CHAPTER_NAVIGATION_PATTERN.containsMatchIn(label)) continue
            val href = anchor.attr("href").trim()
            val resolved = PageMetadataExtractor.resolveHttpUrl(href, "https://$host/")
                ?: continue
            val number = chapterNumber(resolved, host) ?: continue
            val routeHost = DomainNormalizer.normalizedHostFromUrl(resolved)
                ?: continue
            if (routeHost != host) continue
            val numberText = number.stripTrailingZeros().toPlainString()
            val chapterLabel = if (
                host == "demonicrevolution.com" ||
                host == "www.demonicrevolution.com"
            ) {
                localizedMessage(
                    "Chapter $numberText",
                    "Capítulo $numberText",
                )
            } else {
                label.takeIf(String::isNotEmpty)
                    ?: "Chapter $numberText"
            }
            if (!seenUrls.add(resolved) || seenNumbers.any { it.compareTo(number) == 0 }) {
                return null
            }
            if (chapters.isNotEmpty() && seenNumbers.last() <= number) return null
            seenNumbers += number
            chapters += ChapterEntry(
                number = number,
                chapter = ParsedChapter(
                    sourceKey = "$host:${number.stripTrailingZeros().toPlainString()}",
                    label = chapterLabel,
                    url = resolved,
                    publishedAtEpochMillis = null,
                ),
            )
            if (chapters.size == MAX_RECENT_CHAPTERS) break
        }
        return chapters.takeIf { it.size >= MIN_RECENT_CHAPTERS }
    }

    private fun findSeriesCover(
        html: org.jsoup.nodes.Document,
        title: String,
        pageUrl: String,
        expectedHost: String,
    ): String? {
        val normalizedTitle = normalizeImageLabel(title)
        if (normalizedTitle.isEmpty()) return null
        return html.select("img[src], img[data-src], img[data-lazy-src], img[data-original], img[srcset]")
            .firstNotNullOfOrNull { image ->
                val url = image.imageUrls()
                    .firstNotNullOfOrNull { PageMetadataExtractor.resolveHttpUrl(it, pageUrl) }
                    ?.takeIf { isSameHostHttpsUrl(it, expectedHost) }
                    ?: return@firstNotNullOfOrNull null
                val imageLabel = normalizeImageLabel(
                    listOf(image.attr("alt"), image.attr("title"), imageFileName(url))
                        .joinToString(" "),
                )
                url.takeIf {
                    imageLabel.isNotEmpty() &&
                        (imageLabel.contains(normalizedTitle) || normalizedTitle.contains(imageLabel))
                }
            }
    }

    private fun Element.imageUrls(): Sequence<String> = sequenceOf(
        attr("src"),
        attr("data-src"),
        attr("data-lazy-src"),
        attr("data-original"),
        attr("srcset").substringBefore(',').trim().substringBefore(' '),
    ).filter(String::isNotBlank)

    private fun imageFileName(rawUrl: String): String = try {
        URI(rawUrl).path.orEmpty().substringAfterLast('/')
            .substringBeforeLast('.')
            .replace('-', ' ')
            .replace('_', ' ')
    } catch (_: URISyntaxException) {
        ""
    }

    private fun normalizeImageLabel(value: String): String =
        value.lowercase(Locale.ROOT).replace(NON_ALPHANUMERIC_PATTERN, " ").trim()

    private fun isSameHostHttpsUrl(rawUrl: String, expectedHost: String): Boolean {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return false
        }
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.rawUserInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            DomainNormalizer.normalizedHostFromUrl(rawUrl) == expectedHost
    }

    private fun chapterNumber(rawUrl: String, expectedHost: String? = null): BigDecimal? {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return null
        }
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
        if (host == "darkmagiciantransmigrate.com" || host == "www.darkmagiciantransmigrate.com") {
            val match = DARK_PATTERN.matchEntire(uri.path.orEmpty()) ?: return null
            return match.groupValues[1].replace('-', '.').toBigDecimalOrNull()?.stripTrailingZeros()
        }
        if (host == "demonicrevolution.com" || host == "www.demonicrevolution.com") {
            val match = DEMONIC_PATTERN.matchEntire(uri.path.orEmpty()) ?: return null
            return match.groupValues[1].replace('-', '.').toBigDecimalOrNull()?.stripTrailingZeros()
        }
        if (modelDomain == expectedHost && host == modelDomain) {
            val match = GENERIC_WORDPRESS_CHAPTER_PATTERN.matchEntire(uri.path.orEmpty()) ?: return null
            return match.groupValues[2].replace('-', '.').toBigDecimalOrNull()?.stripTrailingZeros()
        }
        return null
    }

    private fun isSupportedHost(host: String): Boolean =
        modelDomain?.let { host == it } ?: (host in SUPPORTED_HOSTS)

    private fun noMatch() = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            "The manga or chapter URL does not match a supported WordPress source.",
            "O endereço do mangá ou capítulo não corresponde a uma fonte WordPress compatível.",
        ),
        issue = SiteParseIssue.NO_MATCH,
    )

    private fun invalidPage() = SiteParseResult.Failure(
        reason = localizedMessage(
            "The manga page is invalid or exceeds the parsing size limit.",
            "A página do mangá é inválida ou excede o limite de análise.",
        ),
        issue = SiteParseIssue.INVALID_HTML,
    )

    private val incomplete = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            "The WordPress manga page did not expose a verifiable recent chapter list.",
            "A página WordPress do mangá não apresentou uma lista recente de capítulos que pudesse ser validada.",
        ),
        issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
    )

    private data class ChapterEntry(
        val number: BigDecimal,
        val chapter: ParsedChapter,
    )

    private companion object {
        const val MIN_RECENT_CHAPTERS = 3
        const val MAX_RECENT_CHAPTERS = 100
        val SUPPORTED_HOSTS = setOf(
            "darkmagiciantransmigrate.com",
            "www.darkmagiciantransmigrate.com",
            "demonicrevolution.com",
            "www.demonicrevolution.com",
        )
        val DARK_PATTERN =
            Regex("""(?i)^/manga/.+-chapter-([0-9]+(?:-[0-9]+)?)/?$""")
        val DEMONIC_PATTERN =
            Regex("""(?i)^/manga/demonic-evolution-chapter-([0-9]+(?:-[0-9]+)?)/?$""")
        val GENERIC_WORDPRESS_CHAPTER_PATTERN =
            Regex("""(?i)^/manga/([a-z0-9]+(?:-[a-z0-9]+)*)-chapter-([0-9]+(?:-[0-9]+)?)/?$""")
        val CHAPTER_NAVIGATION_PATTERN =
            Regex("""(?i)^\s*(?:first\s+chapter|new\s+chapter)(?:\s*chapter)?\b""")
        val NON_ALPHANUMERIC_PATTERN = Regex("[^a-z0-9]+")
    }
}
