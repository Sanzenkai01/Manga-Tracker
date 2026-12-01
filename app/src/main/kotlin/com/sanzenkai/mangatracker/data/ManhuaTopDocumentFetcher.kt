package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.data.network.JsonDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.JsonFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.parsers.site.ManhuaTopParser
import java.net.URI
import java.net.URISyntaxException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class ManhuaTopDocumentFetcher(
    private val htmlFetcher: HtmlDocumentFetcher,
    private val jsonFetcher: JsonDocumentFetcher,
) : HtmlDocumentFetcher {
    override suspend fun fetch(rawUrl: String): HtmlFetchResult {
        val route = routeFor(rawUrl) ?: return htmlFetcher.fetch(rawUrl)
        val seriesUrl = seriesUrlFor(rawUrl, route.slug) ?: return htmlFetcher.fetch(rawUrl)
        val fetched = htmlFetcher.fetch(seriesUrl)
        if (fetched !is HtmlFetchResult.Success) return fetched
        val document = fetched.document
        val actualRoute = routeFor(document.pageUrl)
        if (actualRoute == null ||
            actualRoute.slug != route.slug ||
            actualRoute.host !in SUPPORTED_HOSTS
        ) {
            return htmlFetcher.fetch(rawUrl)
        }

        val path = "/manhua/${route.slug}/?tab=chapters&chapter_page=1&chapter_order=desc"
        val encodedPath = URLEncoder.encode(path, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val requestUrl =
            "https://manhuatop.org/api/reader?resource=chapters&path=$encodedPath"
        return when (val result = jsonFetcher.fetch(requestUrl)) {
            is JsonFetchResult.Success -> HtmlFetchResult.Success(
                document.withSupplementalData(
                    requestedUrl = rawUrl,
                    values = mapOf(ManhuaTopParser.CHAPTERS_RESPONSE_KEY to result.json),
                ),
            )
            is JsonFetchResult.Failure -> HtmlFetchResult.Success(
                document.withSupplementalData(
                    requestedUrl = rawUrl,
                    values = mapOf(ManhuaTopParser.CHAPTERS_FAILURE_KEY to result.reason),
                ),
            )
        }
    }

    private fun ParserDocument.withSupplementalData(
        requestedUrl: String,
        values: Map<String, String>,
    ) = copy(
        requestedUrl = requestedUrl,
        supplementalData = supplementalData + values,
    )

    private fun routeFor(rawUrl: String): MangaRoute? = try {
        val uri = URI(rawUrl)
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
        if (host !in SUPPORTED_HOSTS ||
            uri.scheme !in setOf("http", "https") ||
            uri.rawUserInfo != null
        ) {
            null
        } else {
            val slug = SERIES_PATTERN.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)
                ?: CHAPTER_PATTERN.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)
                ?: return null
            MangaRoute(host, slug.lowercase())
        }
    } catch (_: URISyntaxException) {
        null
    }

    private fun seriesUrlFor(rawUrl: String, slug: String): String? = try {
        val uri = URI(rawUrl)
        URI(uri.scheme, null, uri.host, uri.port, "/manhua/$slug/", null, null).toASCIIString()
    } catch (_: URISyntaxException) {
        null
    }

    private data class MangaRoute(val host: String, val slug: String)

    private companion object {
        val SUPPORTED_HOSTS = setOf("manhuatop.org", "www.manhuatop.org")
        val SERIES_PATTERN = Regex("""(?i)^/manhua/([a-z0-9-]+)/?$""")
        val CHAPTER_PATTERN = Regex("""(?i)^/manhua/([a-z0-9-]+)/chapter-[a-z0-9.-]+/?$""")
    }
}
