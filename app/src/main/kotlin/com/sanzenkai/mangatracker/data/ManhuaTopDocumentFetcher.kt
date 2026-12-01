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
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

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

        val mergedItems = JSONArray()
        var total = 0
        var reachedLastPage = false
        for (page in 1..MAX_CHAPTER_PAGES) {
            val path =
                "/manhua/${route.slug}/?tab=chapters&chapter_page=$page&chapter_order=desc"
            val encodedPath =
                URLEncoder.encode(path, StandardCharsets.UTF_8.name()).replace("+", "%20")
            val requestUrl =
                "https://manhuatop.org/api/reader?resource=chapters&path=$encodedPath"
            when (val result = jsonFetcher.fetch(requestUrl)) {
                is JsonFetchResult.Success -> {
                    val root = try {
                        JSONObject(result.json)
                    } catch (_: JSONException) {
                        return HtmlFetchResult.Success(
                            document.withSupplementalData(
                                requestedUrl = rawUrl,
                                values = mapOf(
                                    ManhuaTopParser.CHAPTERS_FAILURE_KEY to
                                        "The public chapter endpoint returned invalid JSON.",
                                ),
                            ),
                        )
                    }
                    val items = root.optJSONArray("items")
                        ?: return HtmlFetchResult.Success(
                            document.withSupplementalData(
                                requestedUrl = rawUrl,
                                values = mapOf(
                                    ManhuaTopParser.CHAPTERS_FAILURE_KEY to
                                        "The public chapter endpoint returned no chapter list.",
                                ),
                            ),
                        )
                    if (root.optInt("page", page) != page ||
                        items.length() > CHAPTERS_PER_PAGE
                    ) {
                        return HtmlFetchResult.Success(
                            document.withSupplementalData(
                                requestedUrl = rawUrl,
                                values = mapOf(
                                    ManhuaTopParser.CHAPTERS_FAILURE_KEY to
                                        "The public chapter endpoint returned an invalid page.",
                                ),
                            ),
                        )
                    }
                    for (index in 0 until items.length()) {
                        mergedItems.put(items.get(index))
                    }
                    if (root.optInt("total", 0) > 0) {
                        total = root.optInt("total")
                    }
                    val hasMore = root.optBoolean("hasMore", false)
                    if (!hasMore) {
                        reachedLastPage = true
                        break
                    }
                }
                is JsonFetchResult.Failure -> return HtmlFetchResult.Success(
                    document.withSupplementalData(
                        requestedUrl = rawUrl,
                        values = mapOf(
                            ManhuaTopParser.CHAPTERS_FAILURE_KEY to result.reason,
                        ),
                    ),
                )
            }
        }
        val hasMore = !reachedLastPage || (total > 0 && mergedItems.length() < total)
        val combined = JSONObject()
            .put("items", mergedItems)
            .put("page", 1)
            .put("hasMore", hasMore)
            .put("total", if (total > 0) total else mergedItems.length())
            .put("order", "desc")
        return HtmlFetchResult.Success(
            document.withSupplementalData(
                requestedUrl = rawUrl,
                values = mapOf(ManhuaTopParser.CHAPTERS_RESPONSE_KEY to combined.toString()),
            ),
        )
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
        const val CHAPTERS_PER_PAGE = 50
        const val MAX_CHAPTER_PAGES = 20
    }
}
