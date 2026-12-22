package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.parsers.site.VortexScansParser
import java.math.BigDecimal
import java.net.URI
import java.net.URISyntaxException

class ThreeNewMangaSitesDocumentFetcher(
    private val htmlFetcher: HtmlDocumentFetcher,
) : HtmlDocumentFetcher {
    private val vortexScansParser = VortexScansParser()

    override suspend fun fetch(rawUrl: String): HtmlFetchResult {
        val vortexRoute = vortexRouteForChapter(rawUrl)
        if (vortexRoute != null) {
            return fetchVortexChapterWindow(rawUrl, vortexRoute)
        }
        val seriesUrl = seriesPageUrlForChapter(rawUrl) ?: return htmlFetcher.fetch(rawUrl)
        return when (val result = htmlFetcher.fetch(seriesUrl)) {
            is HtmlFetchResult.Success -> HtmlFetchResult.Success(
                result.document.copy(requestedUrl = rawUrl),
            )
            is HtmlFetchResult.Failure -> result
        }
    }

    private suspend fun fetchVortexChapterWindow(
        requestedUrl: String,
        route: VortexRoute,
    ): HtmlFetchResult {
        val seriesResult = htmlFetcher.fetch(route.seriesUrl)
        if (seriesResult is HtmlFetchResult.Failure) return seriesResult
        val seriesDocument = (seriesResult as HtmlFetchResult.Success)
            .document
            .copy(requestedUrl = requestedUrl)
        val seriesPage = (vortexScansParser.parse(seriesDocument) as? SiteParseResult.Success)
            ?.page
            ?: return HtmlFetchResult.Success(seriesDocument)
        val knownRecentNumbers = seriesPage.chapters
            .mapNotNull { vortexScansParser.chapterNumber(it.url) }
            .filter { it > route.chapterNumber }
            .toSet()
        if (knownRecentNumbers.isEmpty()) return HtmlFetchResult.Success(seriesDocument)

        val adjacentChapterUrls = fetchAdjacentChapterUrls(
            requestedUrl = requestedUrl,
            knownRecentNumbers = knownRecentNumbers,
        )
        if (adjacentChapterUrls.isEmpty()) return HtmlFetchResult.Success(seriesDocument)
        return HtmlFetchResult.Success(
            seriesDocument.copy(
                supplementalData = seriesDocument.supplementalData +
                    (VortexScansParser.SUPPLEMENTAL_CHAPTER_URLS to adjacentChapterUrls.joinToString("\n")),
            ),
        )
    }

    private suspend fun fetchAdjacentChapterUrls(
        requestedUrl: String,
        knownRecentNumbers: Set<BigDecimal>,
    ): List<String> {
        val initialResult = htmlFetcher.fetch(requestedUrl)
        var currentDocument = (initialResult as? HtmlFetchResult.Success)
            ?.document
            ?.copy(requestedUrl = requestedUrl)
            ?: return emptyList()
        val visitedUrls = mutableSetOf(requestedUrl)
        val adjacentChapterUrls = mutableListOf<String>()
        repeat(MAX_ADJACENT_CHAPTER_FETCHES) {
            val nextUrl = vortexScansParser.nextChapterUrl(currentDocument) ?: return adjacentChapterUrls
            val nextNumber = vortexScansParser.chapterNumber(nextUrl) ?: return adjacentChapterUrls
            if (nextNumber in knownRecentNumbers || !visitedUrls.add(nextUrl)) {
                return adjacentChapterUrls
            }
            val nextResult = htmlFetcher.fetch(nextUrl)
            currentDocument = (nextResult as? HtmlFetchResult.Success)
                ?.document
                ?.copy(requestedUrl = nextUrl)
                ?: return adjacentChapterUrls
            if (vortexScansParser.nextChapterUrl(currentDocument) == null) {
                return adjacentChapterUrls
            }
            adjacentChapterUrls += nextUrl
        }
        return adjacentChapterUrls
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
                vortexRouteForChapter(rawUrl)?.seriesUrl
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

    private fun vortexRouteForChapter(rawUrl: String): VortexRoute? {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return null
        }
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
        if (host !in VORTEX_HOSTS ||
            !uri.scheme.equals("https", ignoreCase = true) ||
            uri.rawUserInfo != null ||
            (uri.port != -1 && uri.port != 443)
        ) {
            return null
        }
        val match = VORTEX_CHAPTER_PATH.matchEntire(uri.rawPath.orEmpty()) ?: return null
        val chapterNumber = match.groupValues[2]
            .replace('-', '.')
            .toBigDecimalOrNull()
            ?.stripTrailingZeros()
            ?: return null
        return VortexRoute(
            host = host,
            slug = match.groupValues[1],
            chapterNumber = chapterNumber,
        )
    }

    private data class VortexRoute(
        val host: String,
        val slug: String,
        val chapterNumber: BigDecimal,
    ) {
        val seriesUrl: String get() = "https://$host/series/$slug"
    }

    private companion object {
        const val MAX_ADJACENT_CHAPTER_FETCHES = 20
        val VORTEX_HOSTS = setOf("vortexscans.org", "www.vortexscans.org")
        val VORTEX_CHAPTER_PATH =
            Regex("""(?i)^/series/([^/]+)/chapter-([0-9]+(?:[.-][0-9]+)?)/?$""")
        val DARK_CHAPTER_PATH =
            Regex("""(?i)^/manga/.+-chapter-[0-9]+(?:-[0-9]+)?/?$""")
        val DEMONIC_CHAPTER_PATH =
            Regex("""(?i)^/manga/demonic-evolution-chapter-[0-9]+(?:-[0-9]+)?/?$""")
    }
}
