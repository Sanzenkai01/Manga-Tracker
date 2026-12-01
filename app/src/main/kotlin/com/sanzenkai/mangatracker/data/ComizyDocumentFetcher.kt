package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import java.net.URI
import java.net.URISyntaxException

class ComizyDocumentFetcher(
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
        return try {
            URI("https", null, uri.host, -1, "/${match.groupValues[1]}", null, null)
                .toASCIIString()
        } catch (_: URISyntaxException) {
            null
        }
    }

    private companion object {
        val SUPPORTED_HOSTS = setOf("comizy.io", "www.comizy.io")
        val CHAPTER_PATH_PATTERN = Regex(
            """(?i)^/([a-z0-9]+(?:-[a-z0-9]+)*)/chapter-[0-9]+(?:[.-][0-9]+)?/?$""",
        )
    }
}
