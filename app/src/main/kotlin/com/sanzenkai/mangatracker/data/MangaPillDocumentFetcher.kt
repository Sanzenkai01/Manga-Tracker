package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import java.net.URI
import java.net.URISyntaxException

class MangaPillDocumentFetcher(
    private val htmlFetcher: HtmlDocumentFetcher,
) : HtmlDocumentFetcher {
    override suspend fun fetch(rawUrl: String): HtmlFetchResult {
        val seriesUrl = seriesPageUrlForChapter(rawUrl) ?: return htmlFetcher.fetch(rawUrl)
        return when (val result = htmlFetcher.fetch(seriesUrl)) {
            is HtmlFetchResult.Success -> HtmlFetchResult.Success(
                result.document.copy(requestedUrl = rawUrl),
            )
            is HtmlFetchResult.Failure -> result
        }
    }

    private fun seriesPageUrlForChapter(rawUrl: String): String? {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return null
        }
        val host = uri.host?.lowercase() ?: return null
        if (host !in SUPPORTED_HOSTS ||
            !uri.scheme.equals("https", ignoreCase = true) ||
            uri.rawUserInfo != null ||
            (uri.port != -1 && uri.port != 443)
        ) {
            return null
        }
        val match = CHAPTER_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty()) ?: return null
        val seriesSlug = match.groupValues[3]
            .removeSuffix("-chapter-${match.groupValues[4]}")
            .takeIf(String::isNotEmpty)
            ?: return null
        return try {
            URI("https", null, uri.host, -1, "/manga/${match.groupValues[1]}/$seriesSlug", null, null)
                .toASCIIString()
        } catch (_: URISyntaxException) {
            null
        }
    }

    private companion object {
        val SUPPORTED_HOSTS = setOf("mangapill.com", "www.mangapill.com")
        val CHAPTER_PATH_PATTERN = Regex(
            """(?i)^/chapters/([0-9]+)-([0-9]+)/([a-z0-9]+(?:-[a-z0-9]+)*)-chapter-([0-9]+(?:[.-][0-9]+)?)/?$""",
        )
    }
}
