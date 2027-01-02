package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.core.parser.engine.PageMetadataExtractor
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import org.jsoup.Jsoup

data class PublicHomePost(
    val title: String,
    val url: String,
    val coverUrl: String?,
)

sealed interface MundoHentaiHomePageResult {
    data class Success(val posts: List<PublicHomePost>) : MundoHentaiHomePageResult

    data class Failure(val reason: String) : MundoHentaiHomePageResult
}

class MundoHentaiHomePageParser {
    fun parse(document: ParserDocument): MundoHentaiHomePageResult {
        if (document.html.length > MAX_DOCUMENT_CHARACTERS) {
            return failure("The home page exceeds the parsing size limit.")
        }
        if (document.contentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase(Locale.ROOT) !in ALLOWED_CONTENT_TYPES
        ) {
            return failure("The home page did not return HTML.")
        }
        if (!isSafeSiteUrl(document.pageUrl)) {
            return failure("The home page resolved outside its configured site.")
        }

        val page = Jsoup.parse(document.html, document.pageUrl)
        val posts = page.select(".lista > ul > li").mapNotNull { card ->
            val link = card.select("a[href]").firstOrNull { candidate ->
                candidate.selectFirst(".thumb-imagem") != null ||
                    candidate.selectFirst(".thumb-titulo") != null
            } ?: card.selectFirst("a[href]") ?: return@mapNotNull null
            val url = PageMetadataExtractor.resolveHttpUrl(link.attr("href"), document.pageUrl)
                ?: return@mapNotNull null
            if (!isSafeSiteUrl(url)) {
                return@mapNotNull null
            }
            val title = card.selectFirst(".thumb-titulo")
                ?.text()
                ?.trim()
                ?.takeIf { it.isNotEmpty() && it.length <= MAX_TITLE_CHARACTERS }
                ?: return@mapNotNull null
            val imageElement = card.selectFirst(".thumb-imagem img")
            val imageUrl = imageElement
                ?.let {
                    it.attr("src").takeIf(String::isNotEmpty)
                        ?: it.attr("data-src").takeIf(String::isNotEmpty)
                        ?: it.attr("data-lazy-src").takeIf(String::isNotEmpty)
                        ?: it.attr("data-original").takeIf(String::isNotEmpty)
                }
                ?.takeIf(String::isNotEmpty)
                ?.let { safeCoverUrl(it, document.pageUrl) }
            PublicHomePost(
                title = title,
                url = stableUrl(url) ?: return@mapNotNull null,
                coverUrl = imageUrl,
            )
        }
        if (posts.size > MAX_POSTS) {
            return failure("The home page contains more releases than can be safely checked.")
        }
        return MundoHentaiHomePageResult.Success(posts.distinctBy { it.url })
    }

    private fun safeCoverUrl(rawUrl: String, baseUrl: String): String? {
        val resolved = PageMetadataExtractor.resolveHttpUrl(rawUrl, baseUrl) ?: return null
        val uri = try {
            URI(resolved)
        } catch (_: URISyntaxException) {
            return null
        }
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            uri.userInfo != null ||
            (uri.port != -1 && uri.port != 443) ||
            DomainNormalizer.normalizedHostFromUrl(resolved) != SITE_HOST
        ) {
            return null
        }
        return stableUrl(resolved)
    }

    private fun isSafeSiteUrl(rawUrl: String): Boolean {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return false
        }
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.userInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            DomainNormalizer.normalizedHostFromUrl(rawUrl) == SITE_HOST
    }

    private fun stableUrl(rawUrl: String): String? =
        try {
            val uri = URI(rawUrl).normalize()
            URI(uri.scheme, uri.authority, uri.path, uri.query, null).toASCIIString()
        } catch (_: URISyntaxException) {
            null
        }

    private fun failure(reason: String) = MundoHentaiHomePageResult.Failure(reason)

    private companion object {
        const val SITE_HOST = "mundohentaioficial.com"
        const val MAX_DOCUMENT_CHARACTERS = 2 * 1024 * 1024
        const val MAX_POSTS = 100
        const val MAX_TITLE_CHARACTERS = 500
        val ALLOWED_CONTENT_TYPES = setOf("text/html", "application/xhtml+xml")
    }
}
