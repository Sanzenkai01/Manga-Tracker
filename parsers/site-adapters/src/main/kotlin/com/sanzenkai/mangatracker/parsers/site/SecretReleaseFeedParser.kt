package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.ParsedChapter
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.core.parser.engine.PageMetadataExtractor
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

sealed interface SecretReleaseFeedResult {
    data class Success(val chapters: List<ParsedChapter>) : SecretReleaseFeedResult

    data class Failure(val reason: String) : SecretReleaseFeedResult
}

class SecretReleaseFeedParser {
    fun parse(document: ParserDocument, expectedHost: String): SecretReleaseFeedResult {
        if (document.html.length > MAX_FEED_CHARACTERS) {
            return failure("The release feed exceeds the parsing size limit.")
        }
        if (document.contentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase(Locale.ROOT) !in ALLOWED_CONTENT_TYPES
        ) {
            return failure("The release source did not return an RSS or Atom document.")
        }

        val normalizedExpectedHost = DomainNormalizer.normalizedHostFromUrl("https://$expectedHost")
            ?: return failure("The configured release source host is invalid.")
        if (DomainNormalizer.normalizedHostFromUrl(document.pageUrl) != normalizedExpectedHost) {
            return failure("The release feed resolved outside its configured site.")
        }

        val xml = try {
            Jsoup.parse(document.html, document.pageUrl, Parser.xmlParser())
        } catch (_: IllegalArgumentException) {
            return failure("The release source returned invalid feed data.")
        }
        val root = xml.children().firstOrNull()
        val channel = root
            ?.takeIf { it.normalName() == "rss" }
            ?.children()
            ?.firstOrNull { it.normalName() == "channel" }
            ?: return failure("The release source did not return a valid RSS channel.")
        if (channel.children().firstOrNull { it.normalName() == "title" }
                ?.text()
                ?.isNotBlank() != true
        ) {
            return failure("The RSS channel does not identify its source.")
        }

        val items = channel.children().filter { it.normalName() == "item" }
        if (items.size > MAX_FEED_ENTRIES) {
            return failure("The RSS feed contains more entries than can be safely validated.")
        }

        val chapters = mutableListOf<ParsedChapter>()
        for (item in items) {
            val title = item.children()
                .firstOrNull { it.normalName() == "title" }
                ?.text()
                ?.trim()
                ?.takeIf { it.isNotEmpty() && it.length <= MAX_TITLE_CHARACTERS }
                ?: return failure("An RSS entry has a missing or invalid title.")
            val itemUrl = item.children()
                .firstOrNull { it.normalName() == "link" }
                ?.text()
                ?.trim()
                ?.takeIf(String::isNotEmpty)
                ?.let { PageMetadataExtractor.resolveHttpUrl(it, document.pageUrl) }
                ?: return failure("An RSS entry has a missing or invalid link.")
            if (DomainNormalizer.normalizedHostFromUrl(itemUrl) != normalizedExpectedHost) {
                return failure("An RSS entry links outside its configured site.")
            }
            val stableUrl = stableUrl(itemUrl)
                ?: return failure("An RSS entry has an invalid canonical link.")
            val publishedAt = item.children()
                .firstOrNull { it.normalName() == "pubdate" }
                ?.text()
                ?.trim()
                ?.takeIf(String::isNotEmpty)
                ?.let(PageMetadataExtractor::parseEpochMillis)

            chapters += ParsedChapter(
                sourceKey = stableUrl,
                label = title,
                url = stableUrl,
                publishedAtEpochMillis = publishedAt,
            )
        }

        return SecretReleaseFeedResult.Success(chapters.distinctBy { it.sourceKey })
    }

    private fun stableUrl(rawUrl: String): String? {
        return try {
            val uri = URI(rawUrl).normalize()
            URI(uri.scheme, uri.authority, uri.path, uri.query, null).toASCIIString()
        } catch (_: URISyntaxException) {
            null
        }
    }

    private fun failure(reason: String) = SecretReleaseFeedResult.Failure(reason)

    private companion object {
        const val MAX_FEED_CHARACTERS = 2 * 1024 * 1024
        const val MAX_FEED_ENTRIES = 100
        const val MAX_TITLE_CHARACTERS = 500
        val ALLOWED_CONTENT_TYPES = setOf(
            "application/rss+xml",
            "application/atom+xml",
            "application/xml",
            "text/xml",
        )
    }
}
