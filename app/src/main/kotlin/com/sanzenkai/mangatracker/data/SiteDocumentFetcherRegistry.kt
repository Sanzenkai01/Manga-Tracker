package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.data.network.JsonDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.SafeJsonFetcher
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer

internal class DomainDocumentFetcher(
    private val fallbackFetcher: HtmlDocumentFetcher,
    private val fetchersByDomain: Map<String, HtmlDocumentFetcher>,
) : HtmlDocumentFetcher {
    private val unknownDomainFetcher = UnknownDomainModelDocumentFetcher(fallbackFetcher)

    override suspend fun fetch(rawUrl: String): HtmlFetchResult {
        val domain = DomainNormalizer.normalizedHostFromUrl(rawUrl)
        return (domain?.let(fetchersByDomain::get) ?: unknownDomainFetcher).fetch(rawUrl)
    }
}

internal object SiteDocumentFetcherRegistry {
    fun create(
        fallbackHtmlFetcher: HtmlDocumentFetcher,
        defaultJsonFetcher: JsonDocumentFetcher,
        appVersionName: String,
        deviceLanguage: String,
    ): HtmlDocumentFetcher {
        val fetchersByDomain = mutableMapOf<String, HtmlDocumentFetcher>()
        fun register(domains: Set<String>, fetcher: HtmlDocumentFetcher) {
            domains.forEach { domain ->
                check(fetchersByDomain.put(domain, fetcher) == null) {
                    "A site document fetcher is already registered for '$domain'."
                }
            }
        }

        register(
            setOf("mangapill.com", "www.mangapill.com"),
            MangaPillDocumentFetcher(fallbackHtmlFetcher),
        )
        register(
            setOf(
                "vortexscans.org",
                "www.vortexscans.org",
                "darkmagiciantransmigrate.com",
                "www.darkmagiciantransmigrate.com",
                "demonicrevolution.com",
                "www.demonicrevolution.com",
            ),
            ThreeNewMangaSitesDocumentFetcher(fallbackHtmlFetcher),
        )
        register(
            setOf("comizy.io", "www.comizy.io"),
            ComizyDocumentFetcher(fallbackHtmlFetcher),
        )
        register(
            setOf("www.webtoons.com", "webtoons.com"),
            WebtoonDocumentFetcher(fallbackHtmlFetcher),
        )
        register(
            setOf("mangadex.org", "www.mangadex.org"),
            MangaDexDocumentFetcher(
                htmlFetcher = fallbackHtmlFetcher,
                jsonFetcher = SafeJsonFetcher(
                    allowedHosts = setOf("api.mangadex.org"),
                    requestHeadersByHost = mapOf(
                        "api.mangadex.org" to mapOf(
                            "User-Agent" to
                                "MangaTracker/$appVersionName (+https://github.com/Sanzenkai01/Manga-Tracker)",
                        ),
                    ),
                ),
                deviceLanguage = deviceLanguage,
            ),
        )
        register(
            setOf("roliascan.com", "www.roliascan.com"),
            RoliaScanDocumentFetcher(
                htmlFetcher = fallbackHtmlFetcher,
                jsonFetcher = SafeJsonFetcher(allowedHosts = setOf("roliascan.com")),
            ),
        )
        register(
            setOf("manhuatop.org", "www.manhuatop.org"),
            ManhuaTopDocumentFetcher(
                htmlFetcher = fallbackHtmlFetcher,
                jsonFetcher = SafeJsonFetcher(allowedHosts = setOf("manhuatop.org")),
            ),
        )
        register(
            setOf("mairimashitairuma-kun.com", "www.mairimashitairuma-kun.com"),
            MairimashitaIrumaKunDocumentFetcher(fallbackHtmlFetcher),
        )
        register(
            setOf("imperiodabritannia.net", "www.imperiodabritannia.net"),
            ImperioDaBritanniaDocumentFetcher(
                htmlFetcher = fallbackHtmlFetcher,
                jsonFetcher = defaultJsonFetcher,
            ),
        )
        return DomainDocumentFetcher(
            fallbackFetcher = fallbackHtmlFetcher,
            fetchersByDomain = fetchersByDomain.toMap(),
        )
    }
}
