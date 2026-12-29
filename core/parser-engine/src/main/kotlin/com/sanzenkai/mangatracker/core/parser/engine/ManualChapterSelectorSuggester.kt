package com.sanzenkai.mangatracker.core.parser.engine

import com.sanzenkai.mangatracker.core.parser.api.ParsedChapter
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import java.math.BigDecimal
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.select.Selector

data class ManualChapterLinkChoice(
    val label: String,
    val url: String,
)

data class ManualChapterSelectorSuggestion(
    val selector: String,
    val chapters: List<ParsedChapter>,
    val titleRule: ExtractionRule?,
    val coverRule: ExtractionRule?,
    val seriesUrlRule: ExtractionRule?,
)

object ManualChapterSelectorSuggester {
    private const val MAX_HTML_CHARACTERS = 2 * 1024 * 1024
    private const val MAX_CHAPTERS = 500
    private const val MAX_ANCESTORS_TO_CHECK = 8
    private const val MAX_SELECTOR_LENGTH = 512
    private val stableClassName = Regex("[A-Za-z_][A-Za-z0-9_-]*")

    fun chapterChoices(document: ParserDocument): List<ManualChapterLinkChoice> {
        if (document.html.length > MAX_HTML_CHARACTERS) return emptyList()
        val host = DomainNormalizer.normalizedHostFromUrl(document.pageUrl) ?: return emptyList()
        val parsed = Jsoup.parse(document.html, document.pageUrl)
        return parsed.select("a[href]")
            .take(MAX_CHAPTERS * 4)
            .mapNotNull { anchor ->
                val url = PageMetadataExtractor.resolveHttpUrl(
                    anchor.attr("href"),
                    document.pageUrl,
                ) ?: return@mapNotNull null
                if (DomainNormalizer.normalizedHostFromUrl(url) != host) return@mapNotNull null
                val identity = PageMetadataExtractor.findChapterIdentity(anchor.text())
                    ?: PageMetadataExtractor.findChapterIdentity(url)
                    ?: return@mapNotNull null
                ManualChapterLinkChoice(
                    label = identity.first,
                    url = url,
                )
            }
            .distinctBy(ManualChapterLinkChoice::url)
            .take(MAX_CHAPTERS)
    }

    fun suggest(
        document: ParserDocument,
        selectedChapterUrl: String,
    ): ManualChapterSelectorSuggestion? {
        if (document.html.length > MAX_HTML_CHARACTERS) return null
        val host = DomainNormalizer.normalizedHostFromUrl(document.pageUrl) ?: return null
        if (DomainNormalizer.normalizedHostFromUrl(selectedChapterUrl) != host) return null
        val parsed = Jsoup.parse(document.html, document.pageUrl)
        val selectedUrl = PageMetadataExtractor.resolveHttpUrl(selectedChapterUrl, document.pageUrl)
            ?: return null
        val selectedAnchor = parsed.select("a[href]")
            .firstOrNull { anchor ->
                PageMetadataExtractor.resolveHttpUrl(anchor.attr("href"), document.pageUrl) ==
                    selectedUrl
            } ?: return null

        return selectedAnchor.parents()
            .take(MAX_ANCESTORS_TO_CHECK)
            .mapNotNull(::selectorFor)
            .distinct()
            .firstNotNullOfOrNull { selector ->
                val rows = try {
                    parsed.select(selector)
                } catch (_: Selector.SelectorParseException) {
                    return@firstNotNullOfOrNull null
                }
                if (rows.size !in MIN_SUGGESTED_CHAPTERS..MAX_CHAPTERS) {
                    return@firstNotNullOfOrNull null
                }
                val chapters = rows.mapNotNull { row ->
                    chapterForRow(row, document, host)
                }
                if (chapters.size != rows.size ||
                    chapters.map(ParsedChapter::url).distinct().size != chapters.size ||
                    chapters.mapNotNull { PageMetadataExtractor.findChapterIdentity(it.label)?.second }
                        .distinct().size != chapters.size ||
                    chapters.none { it.url == selectedUrl }
                ) {
                    return@firstNotNullOfOrNull null
                }
                ManualChapterSelectorSuggestion(
                    selector = selector,
                    chapters = chapters.sortedByDescending {
                        PageMetadataExtractor.findChapterIdentity(it.label)?.second
                            ?.toBigDecimalOrNull() ?: BigDecimal.ZERO
                    },
                    titleRule = titleRule(parsed),
                    coverRule = coverRule(parsed),
                    seriesUrlRule = seriesUrlRule(parsed, document.pageUrl),
                )
            }
    }

    private fun titleRule(document: org.jsoup.nodes.Document): ExtractionRule? = when {
        document.selectFirst("h1")?.text()?.isNotBlank() == true ->
            ExtractionRule(selector = "h1")
        document.title().isNotBlank() -> ExtractionRule(selector = "title")
        document.selectFirst("meta[property='og:title']") != null ->
            ExtractionRule(
                selector = "meta[property='og:title']",
                attribute = "content",
            )
        else -> null
    }

    private fun coverRule(document: org.jsoup.nodes.Document): ExtractionRule? = when {
        document.selectFirst("meta[property='og:image']") != null ->
            ExtractionRule(
                selector = "meta[property='og:image']",
                attribute = "content",
            )
        document.selectFirst("meta[name='twitter:image']") != null ->
            ExtractionRule(
                selector = "meta[name='twitter:image']",
                attribute = "content",
            )
        document.selectFirst("img[itemprop='image'][src]") != null ->
            ExtractionRule(
                selector = "img[itemprop='image']",
                attribute = "src",
            )
        else -> null
    }

    private fun seriesUrlRule(
        document: org.jsoup.nodes.Document,
        pageUrl: String,
    ): ExtractionRule? {
        val canonical = document.selectFirst("link[rel='canonical'][href]")
            ?.attr("href")
            ?.let { PageMetadataExtractor.resolveHttpUrl(it, pageUrl) }
            ?: return null
        if (DomainNormalizer.normalizedHostFromUrl(canonical) !=
            DomainNormalizer.normalizedHostFromUrl(pageUrl) ||
            PageMetadataExtractor.findChapterIdentity(canonical) != null
        ) {
            return null
        }
        return ExtractionRule(
            selector = "link[rel='canonical']",
            attribute = "href",
        )
    }

    private fun selectorFor(element: Element): String? {
        val tag = element.normalName().takeIf(String::isNotBlank) ?: return null
        if (tag !in ROW_TAGS && element.classNames().isEmpty()) return null
        val classes = element.classNames()
            .filter(stableClassName::matches)
            .sorted()
        return (listOf(tag) + classes.map { ".$it" })
            .joinToString(separator = "")
            .takeIf { it.length <= MAX_SELECTOR_LENGTH }
    }

    private fun chapterForRow(
        row: Element,
        document: ParserDocument,
        expectedHost: String,
    ): ParsedChapter? {
        val anchors = row.select("a[href]")
            .mapNotNull { anchor ->
                val url = PageMetadataExtractor.resolveHttpUrl(
                    anchor.attr("href"),
                    document.pageUrl,
                ) ?: return@mapNotNull null
                if (DomainNormalizer.normalizedHostFromUrl(url) != expectedHost) {
                    return@mapNotNull null
                }
                val identity = PageMetadataExtractor.findChapterIdentity(anchor.text())
                    ?: PageMetadataExtractor.findChapterIdentity(url)
                    ?: return@mapNotNull null
                val number = identity.second.toBigDecimalOrNull()
                    ?.takeIf { it >= BigDecimal.ZERO }
                    ?: return@mapNotNull null
                ParsedChapter(
                    sourceKey = url,
                    label = identity.first,
                    url = url,
                    publishedAtEpochMillis = null,
                ) to number
            }
        val chapter = anchors.singleOrNull() ?: return null
        return chapter.first
    }

    private const val MIN_SUGGESTED_CHAPTERS = 3
    private val ROW_TAGS = setOf("article", "dd", "li", "tr")
}
