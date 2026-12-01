package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchFailureCode
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.parsers.site.WebtoonParser

class WebtoonDocumentFetcher(
    private val htmlFetcher: HtmlDocumentFetcher,
) : HtmlDocumentFetcher {
    override suspend fun fetch(rawUrl: String): HtmlFetchResult {
        val route = WebtoonParser.routeFor(rawUrl) ?: return htmlFetcher.fetch(rawUrl)
        val fetched = htmlFetcher.fetch(route.feedUrl)
        if (fetched !is HtmlFetchResult.Success) return fetched
        val actualRoute = WebtoonParser.routeFor(fetched.document.pageUrl)
        if (actualRoute == null ||
            actualRoute.endpoint != WebtoonParser.Endpoint.RSS ||
            actualRoute.titleNo != route.titleNo ||
            actualRoute.seriesPath != route.seriesPath
        ) {
            return HtmlFetchResult.Failure(
                reason = localizedMessage(
                    "The WEBTOON feed redirected to a different series or domain.",
                    "O feed do WEBTOON redirecionou para outra série ou domínio.",
                ),
                code = HtmlFetchFailureCode.REDIRECT_BLOCKED,
            )
        }
        return HtmlFetchResult.Success(
            fetched.document.copy(requestedUrl = rawUrl),
        )
    }
}
