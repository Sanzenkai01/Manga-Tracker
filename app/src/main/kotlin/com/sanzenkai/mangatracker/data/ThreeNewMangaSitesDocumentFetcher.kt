package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import java.net.URI
import java.net.URISyntaxException

class ThreeNewMangaSitesDocumentFetcher(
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
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            uri.rawUserInfo != null ||
            (uri.port != -1 && uri.port != 443)
        ) {
            return null
        }
        return when (host) {
            "vortexscans.org", "www.vortexscans.org" -> {
                val match = VORTEX_CHAPTER_PATH.matchEntire(uri.rawPath.orEmpty()) ?: return null
                "https://$host/series/${match.groupValues[1]}"
            }
            "darkmagiciantransmigrate.com", "www.darkmagiciantransmigrate.com" -> {
                if (DARK_CHAPTER_PATH.matches(uri.rawPath.orEmpty())) "https://$host/" else null
            }
            "demonicrevolution.com", "www.demonicrevolution.com" -> {
                if (DEMONIC_CHAPTER_PATH.matches(uri.rawPath.orEmpty())) "https://$host/" else null
            }
            else -> null
        }
    }

    private companion object {
        val VORTEX_CHAPTER_PATH =
            Regex("""(?i)^/series/([^/]+)/chapter-[0-9]+(?:[.-][0-9]+)?/?$""")
        val DARK_CHAPTER_PATH =
            Regex("""(?i)^/manga/.+-chapter-[0-9]+(?:-[0-9]+)?/?$""")
        val DEMONIC_CHAPTER_PATH =
            Regex("""(?i)^/manga/demonic-evolution-chapter-[0-9]+(?:-[0-9]+)?/?$""")
    }
}
