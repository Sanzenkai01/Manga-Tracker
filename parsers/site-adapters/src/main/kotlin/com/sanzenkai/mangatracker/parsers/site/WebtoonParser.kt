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
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

class WebtoonParser : SiteParser {
    override val id: String = "webtoon-rss"

    override fun match(document: ParserDocument): ParserMatch? {
        val route = routeFor(document.pageUrl) ?: return null
        if (route.endpoint != Endpoint.RSS || !isRssContentType(document.contentType)) return null
        return ParserMatch(
            confidence = 100,
            evidence = localizedMessage(
                "The page is an official WEBTOON RSS feed.",
                "A página é um feed RSS oficial do WEBTOON.",
            ),
        )
    }

    override fun parse(document: ParserDocument): SiteParseResult {
        val feedRoute = routeFor(document.pageUrl)
            ?.takeIf { it.endpoint == Endpoint.RSS && isRssContentType(document.contentType) }
            ?: return SiteParseResult.Failure(
                reason = localizedMessage(
                    "This is not a WEBTOON RSS feed.",
                    "Este não é um feed RSS do WEBTOON.",
                ),
                issue = SiteParseIssue.NO_MATCH,
            )
        if (document.html.length > MAX_FEED_CHARACTERS) {
            return failure("The WEBTOON feed exceeds the parsing size limit.")
        }

        val requestedRoute = routeFor(document.requestedUrl)
            ?: return incomplete("The original WEBTOON link could not be verified.")
        if (requestedRoute.titleNo != feedRoute.titleNo ||
            requestedRoute.seriesPath != feedRoute.seriesPath
        ) {
            return incomplete("The feed does not match the requested WEBTOON series.")
        }

        val xml = try {
            Jsoup.parse(document.html, document.pageUrl, Parser.xmlParser())
        } catch (_: IllegalArgumentException) {
            return failure("The WEBTOON response is not valid RSS.")
        }
        val root = xml.children().firstOrNull()
        val channel = root
            ?.takeIf { it.normalName().equals("rss", ignoreCase = true) }
            ?.children()
            ?.firstOrNull { it.normalName().equals("channel", ignoreCase = true) }
            ?: return failure("The WEBTOON response is not a valid RSS feed.")

        val title = channel.children()
            .firstOrNull { it.normalName().equals("title", ignoreCase = true) }
            ?.text()
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return incomplete("The WEBTOON feed does not identify its series title.")
        val seriesUrl = channel.children()
            .firstOrNull { it.normalName().equals("link", ignoreCase = true) }
            ?.text()
            ?.trim()
            ?.let { PageMetadataExtractor.resolveHttpUrl(it, document.pageUrl) }
            ?.takeIf { url ->
                routeFor(url)?.let {
                    it.endpoint == Endpoint.LIST &&
                        it.titleNo == feedRoute.titleNo &&
                        it.seriesPath == feedRoute.seriesPath
                } == true
            }
            ?: return incomplete("The WEBTOON feed does not link to the matching series page.")

        val items = channel.children()
            .filter { it.normalName().equals("item", ignoreCase = true) }
        if (items.size !in MIN_FEED_ENTRIES..MAX_FEED_ENTRIES) {
            return incomplete("The WEBTOON feed does not contain enough recent episodes to verify ordering.")
        }

        val episodes = items.mapNotNull { item ->
            val episodeTitle = item.children()
                .firstOrNull { it.normalName().equals("title", ignoreCase = true) }
                ?.text()
                ?.trim()
                ?.takeIf(String::isNotEmpty)
            val episodeUrl = item.children()
                .firstOrNull { it.normalName().equals("link", ignoreCase = true) }
                ?.text()
                ?.trim()
                ?.let { PageMetadataExtractor.resolveHttpUrl(it, document.pageUrl) }
            val episodeRoute = episodeUrl?.let(::routeFor)
                ?.takeIf {
                    it.endpoint == Endpoint.VIEWER &&
                        it.titleNo == feedRoute.titleNo &&
                        it.seriesPath == feedRoute.seriesPath
                }
            val publishedAt = item.children()
                .firstOrNull { it.normalName().equals("pubdate", ignoreCase = true) }
                ?.text()
                ?.trim()
                ?.let(PageMetadataExtractor::parseEpochMillis)
            if (episodeTitle == null ||
                episodeUrl == null ||
                episodeRoute?.episodeNo == null ||
                publishedAt == null
            ) {
                null
            } else {
                Episode(
                    title = episodeTitle,
                    url = episodeUrl,
                    number = episodeRoute.episodeNo,
                    publishedAtEpochMillis = publishedAt,
                )
            }
        }
        if (episodes.size != items.size ||
            episodes.map(Episode::url).distinct().size != episodes.size ||
            episodes.zipWithNext().any { (newer, older) ->
                newer.number <= older.number ||
                    newer.publishedAtEpochMillis <= older.publishedAtEpochMillis
            }
        ) {
            return incomplete("The WEBTOON feed is incomplete or does not establish a reliable newest-first episode window.")
        }

        val chapters = episodes.map { episode ->
            val episodeUrl = if (requestedRoute.episodeNo == episode.number) {
                document.requestedUrl
            } else {
                episodeUrlForHost(episode.url, requestedRoute.host)
            }
                ?: return incomplete("The WEBTOON episode link could not be normalized safely.")
            ParsedChapter(
                sourceKey = "webtoon:${feedRoute.titleNo}:${episode.number}",
                label = "${episode.title} — Episode ${episode.number}",
                url = episodeUrl,
                publishedAtEpochMillis = episode.publishedAtEpochMillis,
            )
        }
        return SiteParseResult.Success(
            ParsedSitePage(
                title = title,
                originalCoverUrl = coverUrl(channel, document.pageUrl),
                seriesUrl = requestedRoute.seriesUrl,
                currentChapter = chapters.first(),
                chapters = chapters,
                isChapterListComplete = false,
                metadata = mapOf(FEED_URL_METADATA_KEY to document.pageUrl),
                isLatestChapterKnown = true,
            ),
        )
    }

    private fun coverUrl(channel: org.jsoup.nodes.Element, baseUrl: String): String? {
        val rawUrl = channel.selectFirst("image > url")?.text()?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return null
        val resolved = PageMetadataExtractor.resolveHttpUrl(rawUrl, baseUrl) ?: return null
        val uri = try {
            URI(resolved)
        } catch (_: URISyntaxException) {
            return null
        }
        val host = DomainNormalizer.normalizedHostFromUrl(resolved) ?: return null
        return resolved.takeIf {
            uri.scheme.equals("https", ignoreCase = true) &&
                uri.rawUserInfo == null &&
                (host == "pstatic.net" || host.endsWith(".pstatic.net"))
        }
    }

    private fun episodeUrlForHost(rawUrl: String, host: String): String? {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return null
        }
        return try {
            URI("https", null, host, -1, uri.path, uri.query, null).toASCIIString()
        } catch (_: URISyntaxException) {
            null
        }
    }

    private fun failure(english: String) = SiteParseResult.Failure(
        reason = localizedMessage(
            english,
            when (english) {
                "The WEBTOON feed exceeds the parsing size limit." ->
                    "O feed do WEBTOON excede o limite de tamanho para análise."
                else ->
                    "A resposta do WEBTOON não é um feed RSS válido."
            },
        ),
        issue = SiteParseIssue.INVALID_HTML,
    )

    private fun incomplete(english: String) = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            english,
            when (english) {
                "The original WEBTOON link could not be verified." ->
                    "Não foi possível verificar o link original do WEBTOON."
                "The feed does not match the requested WEBTOON series." ->
                    "O feed não corresponde à série do WEBTOON solicitada."
                "The WEBTOON feed does not identify its series title." ->
                    "O feed do WEBTOON não identifica o título da série."
                "The WEBTOON feed does not link to the matching series page." ->
                    "O feed do WEBTOON não aponta para a página da série correspondente."
                "The WEBTOON feed does not contain enough recent episodes to verify ordering." ->
                    "O feed do WEBTOON não contém episódios recentes suficientes para validar a ordem."
                "The WEBTOON episode link could not be normalized safely." ->
                    "Não foi possível normalizar com segurança o link do episódio do WEBTOON."
                else ->
                    "O feed do WEBTOON está incompleto ou não confirma uma ordem confiável dos episódios."
            },
        ),
        issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
    )

    data class Route(
        val host: String,
        val titleNo: String,
        val seriesPath: String,
        val episodeNo: Long?,
        val endpoint: Endpoint,
        val feedUrl: String,
        val seriesUrl: String,
    )

    enum class Endpoint {
        LIST,
        RSS,
        VIEWER,
    }

    private data class Episode(
        val title: String,
        val url: String,
        val number: Long,
        val publishedAtEpochMillis: Long,
    )

    companion object {
        const val FEED_URL_METADATA_KEY = "webtoon:feed-url"

        const val WEBTOON_HOST = "www.webtoons.com"
        private const val MAX_FEED_CHARACTERS = 2 * 1024 * 1024
        private const val MIN_FEED_ENTRIES = 2
        private const val MAX_FEED_ENTRIES = 100
        private val SUPPORTED_HOSTS = setOf("www.webtoons.com", "webtoons.com")
        private val SERIES_PATH_PATTERN =
            Regex("""^/([a-z]{2}(?:-[a-z]{2})?)/([a-z0-9-]+)/([a-z0-9-]+)/(list|rss)/?$""")
        private val VIEWER_PATH_PATTERN =
            Regex("""^/([a-z]{2}(?:-[a-z]{2})?)/([a-z0-9-]+)/([a-z0-9-]+)/([a-z0-9-]+)/viewer/?$""")
        private val RSS_CONTENT_TYPES =
            setOf("application/rss+xml", "application/xml", "text/xml")

        fun routeFor(rawUrl: String): Route? {
            val uri = try {
                URI(rawUrl.trim())
            } catch (_: URISyntaxException) {
                return null
            }
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
            val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
            if (scheme !in setOf("http", "https") ||
                host !in SUPPORTED_HOSTS ||
                uri.rawUserInfo != null ||
                (uri.port != -1 && uri.port != if (scheme == "https") 443 else 80)
            ) {
                return null
            }
            val titleNo = queryParameter(uri, "title_no")
                ?.takeIf { it.matches(Regex("""[1-9][0-9]{0,11}""")) }
                ?: return null
            val seriesMatch = SERIES_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty())
            val viewerMatch = VIEWER_PATH_PATTERN.matchEntire(uri.rawPath.orEmpty())
            val locale: String
            val category: String
            val slug: String
            val endpoint: Endpoint
            val episodeNo: Long?
            when {
                seriesMatch != null -> {
                    locale = seriesMatch.groupValues[1]
                    category = seriesMatch.groupValues[2]
                    slug = seriesMatch.groupValues[3]
                    endpoint = when (seriesMatch.groupValues[4].lowercase(Locale.ROOT)) {
                        "list" -> Endpoint.LIST
                        else -> Endpoint.RSS
                    }
                    episodeNo = null
                }
                viewerMatch != null -> {
                    locale = viewerMatch.groupValues[1]
                    category = viewerMatch.groupValues[2]
                    slug = viewerMatch.groupValues[3]
                    endpoint = Endpoint.VIEWER
                    episodeNo = queryParameter(uri, "episode_no")
                        ?.toLongOrNull()
                        ?.takeIf { it > 0 }
                        ?: return null
                }
                else -> return null
            }
            val seriesPath = "/$locale/$category/$slug"
            val canonicalSeriesUrl = "https://$WEBTOON_HOST$seriesPath/list?title_no=$titleNo"
            val feedUrl = "https://$WEBTOON_HOST$seriesPath/rss?title_no=$titleNo"
            return Route(
                host = host,
                titleNo = titleNo,
                seriesPath = seriesPath,
                episodeNo = episodeNo,
                endpoint = endpoint,
                feedUrl = feedUrl,
                seriesUrl = if (host == WEBTOON_HOST) canonicalSeriesUrl else {
                    canonicalSeriesUrl.replace(WEBTOON_HOST, host)
                },
            )
        }

        fun isRssContentType(contentType: String?): Boolean =
            contentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase(Locale.ROOT) in RSS_CONTENT_TYPES

        private fun queryParameter(uri: URI, name: String): String? {
            val matchingValues = uri.rawQuery
                ?.split('&')
                .orEmpty()
                .mapNotNull { item ->
                    val separator = item.indexOf('=')
                    if (separator < 0) return@mapNotNull null
                    val key = decodeQueryPart(item.substring(0, separator)) ?: return@mapNotNull null
                    if (key != name) return@mapNotNull null
                    decodeQueryPart(item.substring(separator + 1))
                }
            return matchingValues.singleOrNull()
        }

        private fun decodeQueryPart(value: String): String? = try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
