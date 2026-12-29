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
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

class MadaraThemeParser : ThemeChapterListParser() {
    override val id: String = "madara-theme"
    override val evidence: String
        get() = localizedMessage(
            "Madara series layout markers and its chapter-list structure were found.",
            "Foram encontrados os marcadores de layout Madara e a estrutura da lista de capítulos.",
        )
    override val chapterLinksSelector: String =
        ".listing-chapters_wrap li.wp-manga-chapter a[href]"

    override fun hasThemeStructure(document: Document): Boolean =
        document.selectFirst(".listing-chapters_wrap li.wp-manga-chapter") != null &&
            (document.selectFirst(".summary_image") != null ||
                document.selectFirst(".post-title h1") != null)
}

class MangaThemesiaThemeParser : ThemeChapterListParser() {
    override val id: String = "mangathemesia-theme"
    override val evidence: String
        get() = localizedMessage(
            "MangaThemesia chapter-box and chapter-list markers were found.",
            "Foram encontrados os marcadores de caixa de capítulos e lista do MangaThemesia.",
        )
    override val chapterLinksSelector: String =
        ".bixbox.bxcl .clstyle li a[href]"

    override fun hasThemeStructure(document: Document): Boolean =
        document.selectFirst(".bixbox.bxcl .clstyle") != null &&
            document.selectFirst(".series-title, .seriestu, .thumb") != null
}

abstract class ThemeChapterListParser : SiteParser {
    abstract val evidence: String
    abstract val chapterLinksSelector: String

    protected abstract fun hasThemeStructure(document: Document): Boolean

    override fun match(document: ParserDocument): ParserMatch? {
        val parsed = parseHtml(document) ?: return null
        val host = DomainNormalizer.normalizedHostFromUrl(document.pageUrl) ?: return null
        if (DomainNormalizer.normalizedHostFromUrl(document.requestedUrl) != host ||
            !hasThemeStructure(parsed) ||
            parseChapterLinks(parsed, document.pageUrl, host).size < MIN_CHAPTERS
        ) {
            return null
        }
        return ParserMatch(confidence = THEME_CONFIDENCE, evidence = evidence)
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val host = DomainNormalizer.normalizedHostFromUrl(document.pageUrl)
            ?: return needsConfiguration()
        if (DomainNormalizer.normalizedHostFromUrl(document.requestedUrl) != host) {
            return needsConfiguration()
        }
        val parsed = parseHtml(document) ?: return invalidHtml()
        if (!hasThemeStructure(parsed)) return needsConfiguration()

        val metadata = try {
            PageMetadataExtractor.extract(document)
        } catch (_: IllegalArgumentException) {
            return invalidHtml()
        }
        val chapters = parseChapterLinks(parsed, document.pageUrl, host)
        if (chapters.size < MIN_CHAPTERS) {
            return SiteParseResult.RequiresConfiguration(
                reason = localizedMessage(
                    "The detected theme page did not expose at least three distinct numbered chapters.",
                    "A página do tema detectado não apresentou pelo menos três capítulos numerados distintos.",
                ),
                preview = metadata.copy(chapters = emptyList(), isLatestChapterKnown = false),
                issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
            )
        }
        if (chapters.map(ChapterEntry::number).distinct().size != chapters.size) {
            return needsConfiguration()
        }

        val title = parsed.selectFirst("h1")?.text()?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: metadata.title
            ?: return SiteParseResult.RequiresConfiguration(
                reason = localizedMessage(
                    "The theme chapter list was found, but the series title is missing.",
                    "A lista de capítulos do tema foi encontrada, mas o título da série está ausente.",
                ),
                preview = metadata,
                issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
            )
        val seriesUrl = metadata.seriesUrl?.takeIf {
            DomainNormalizer.normalizedHostFromUrl(it) == host
        } ?: document.pageUrl
        val chaptersNewestFirst = chapters.sortedByDescending(ChapterEntry::number)
            .map(ChapterEntry::chapter)
        val requestedNumber = chapterNumber(document.requestedUrl)
        val currentChapter = requestedNumber?.let { requested ->
            chaptersNewestFirst.firstOrNull {
                chapterNumber(it.url)?.compareTo(requested) == 0
            }
        } ?: chaptersNewestFirst.first()

        return SiteParseResult.Success(
            ParsedSitePage(
                title = title,
                originalCoverUrl = metadata.originalCoverUrl,
                seriesUrl = seriesUrl,
                currentChapter = currentChapter,
                chapters = chaptersNewestFirst,
                isChapterListComplete = false,
                metadata = metadata.metadata,
                platformHints = metadata.platformHints,
                warnings = metadata.warnings,
                isLatestChapterKnown = true,
            ),
        )
    }

    private fun parseChapterLinks(
        document: Document,
        pageUrl: String,
        expectedHost: String,
    ): List<ChapterEntry> {
        val anchors = document.select(chapterLinksSelector)
        if (anchors.size > MAX_THEME_CHAPTERS) return emptyList()

        return anchors.mapNotNull { anchor ->
            val url = PageMetadataExtractor.resolveHttpUrl(anchor.attr("href"), pageUrl)
                ?: return@mapNotNull null
            if (DomainNormalizer.normalizedHostFromUrl(url) != expectedHost) {
                return@mapNotNull null
            }
            val number = chapterNumber(anchor.text()) ?: chapterNumber(url)
                ?: return@mapNotNull null
            val numberLabel = number.stripTrailingZeros().toPlainString()
            val label = anchor.text().trim()
                .takeIf { chapterNumber(it) != null }
                ?: localizedMessage("Chapter $numberLabel", "Capítulo $numberLabel")
            ChapterEntry(
                number = number.stripTrailingZeros(),
                chapter = ParsedChapter(
                    sourceKey = url,
                    label = label,
                    url = url,
                    publishedAtEpochMillis = anchor.selectFirst("time[datetime]")
                        ?.attr("datetime")
                        ?.let(PageMetadataExtractor::parseEpochMillis),
                ),
            )
        }.distinctBy { it.chapter.url }
    }

    private fun parseHtml(document: ParserDocument): Document? =
        try {
            Jsoup.parse(document.html, document.pageUrl)
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun chapterNumber(value: String): BigDecimal? {
        val searchable = value.substringBefore('?').substringBefore('#')
        val match = CHAPTER_NUMBER.find(searchable) ?: return null
        val raw = match.groupValues[1].replace(',', '.')
            .replace(HYPHEN_DECIMAL, "$1.$2")
        return raw.toBigDecimalOrNull()
    }

    private fun needsConfiguration() = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            "The page does not match a supported theme chapter-list structure.",
            "A página não corresponde a uma estrutura reconhecida de lista de capítulos.",
        ),
        issue = SiteParseIssue.NO_MATCH,
    )

    private fun invalidHtml() = SiteParseResult.Failure(
        reason = localizedMessage(
            "The theme page HTML is invalid or could not be parsed.",
            "O HTML da página do tema é inválido ou não pôde ser analisado.",
        ),
        issue = SiteParseIssue.INVALID_HTML,
    )

    private data class ChapterEntry(
        val number: BigDecimal,
        val chapter: ParsedChapter,
    )

    private companion object {
        const val MIN_CHAPTERS = 3
        const val MAX_THEME_CHAPTERS = 800
        const val THEME_CONFIDENCE = 96
        val CHAPTER_NUMBER = Regex(
            """(?i)(?:chapter|chap\.?|ch\.?|cap[ií]tulo|cap\.?)\s*[-_.:#/]?\s*([0-9]+(?:[.,-][0-9]+)?[a-z]?)""",
        )
        val HYPHEN_DECIMAL = Regex("""^([0-9]+)-([0-9]+)$""")
    }
}
