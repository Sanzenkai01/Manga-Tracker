package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.core.parser.engine.PageMetadataExtractor
import com.sanzenkai.mangatracker.core.parser.engine.SyndicationFeedParser
import java.net.URI
import java.net.URISyntaxException

internal class UnknownDomainModelDocumentFetcher(
    private val htmlFetcher: HtmlDocumentFetcher,
) : HtmlDocumentFetcher {
    override suspend fun fetch(rawUrl: String): HtmlFetchResult {
        val initial = htmlFetcher.fetch(rawUrl)
        if (initial !is HtmlFetchResult.Success) return initial

        val requestedHost = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return initial
        val initialDocument = initial.document
        if (DomainNormalizer.normalizedHostFromUrl(initialDocument.pageUrl) != requestedHost) {
            return initial
        }

        var document = initialDocument.copy(requestedUrl = rawUrl)
        if (PageMetadataExtractor.wordpressHints(document).contains("WordPress") &&
            WORDPRESS_CHAPTER_PATH.matches(pathOf(rawUrl).orEmpty())
        ) {
            val rootUrl = originRoot(document.pageUrl)
            if (rootUrl != null && rootUrl != document.pageUrl) {
                val rootResult = htmlFetcher.fetch(rootUrl)
                if (rootResult is HtmlFetchResult.Success &&
                    DomainNormalizer.normalizedHostFromUrl(rootResult.document.pageUrl) == requestedHost &&
                    PageMetadataExtractor.wordpressHints(rootResult.document).contains("WordPress")
                ) {
                    document = rootResult.document.copy(requestedUrl = rawUrl)
                }
            }
        }

        val feedUrl = SyndicationFeedParser.feedUrlFor(document)
            ?.takeIf { DomainNormalizer.normalizedHostFromUrl(it) == requestedHost }
            ?: return HtmlFetchResult.Success(document)
        val feedResult = htmlFetcher.fetch(feedUrl)
        if (feedResult !is HtmlFetchResult.Success ||
            DomainNormalizer.normalizedHostFromUrl(feedResult.document.pageUrl) != requestedHost
        ) {
            return HtmlFetchResult.Success(document)
        }
        return HtmlFetchResult.Success(
            document.copy(
                supplementalData = document.supplementalData +
                    (SyndicationFeedParser.supplementalDataKey(feedUrl) to feedResult.document.html),
            ),
        )
    }

    private fun pathOf(rawUrl: String): String? = try {
        URI(rawUrl).rawPath
    } catch (_: URISyntaxException) {
        null
    }

    private fun originRoot(rawUrl: String): String? = try {
        val uri = URI(rawUrl)
        if (uri.scheme !in setOf("http", "https") || uri.host == null || uri.rawUserInfo != null) {
            null
        } else {
            URI(uri.scheme, null, uri.host, uri.port, "/", null, null).toASCIIString()
        }
    } catch (_: URISyntaxException) {
        null
    }

    private companion object {
        val WORDPRESS_CHAPTER_PATH =
            Regex("""(?i)^/manga/.+-chapter-[0-9]+(?:-[0-9]+)?/?$""")
    }
}
