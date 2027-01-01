package com.sanzenkai.mangatracker.monitoring

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.DiscoveredChapter
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaRepository
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.parsers.site.MundoHentaiHomePageParser
import com.sanzenkai.mangatracker.parsers.site.MundoHentaiHomePageResult
import com.sanzenkai.mangatracker.parsers.site.SecretReleaseFeedParser
import com.sanzenkai.mangatracker.parsers.site.SecretReleaseFeedResult
import java.util.UUID
import kotlinx.coroutines.flow.first

data class SecretSiteCheckResult(
    val sourceKey: String,
    val newChapterCount: Int,
    val failureCode: String? = null,
)

class SecretSiteUpdateCoordinator(
    private val mangaRepository: SecretMangaRepository,
    private val htmlFetcher: HtmlDocumentFetcher,
    private val feedParser: SecretReleaseFeedParser = SecretReleaseFeedParser(),
    private val mundoHentaiHomePageParser: MundoHentaiHomePageParser =
        MundoHentaiHomePageParser(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    suspend fun checkEnabledSources(): List<SecretSiteCheckResult> {
        val sources = mangaRepository.observeSecretSites().first()
        return sources.mapNotNull { source ->
            val key = source.secretSiteKey ?: return@mapNotNull null
            val settings = mangaRepository.observeSecretMonitoringSettings(source.id).first()
            if (settings?.isEnabled == true) check(source, key) else null
        }
    }

    suspend fun checkManually(sourceKey: String): SecretSiteCheckResult {
        val source = mangaRepository.observeSecretSites().first()
            .firstOrNull { it.secretSiteKey == sourceKey }
            ?: return SecretSiteCheckResult(sourceKey, newChapterCount = 0, failureCode = ERROR_SOURCE_MISSING)
        return check(source, sourceKey)
    }

    fun supportsSource(sourceKey: String?): Boolean = sourceKey in SITE_DEFINITIONS

    private suspend fun check(source: Manga, sourceKey: String): SecretSiteCheckResult {
        val definition = SITE_DEFINITIONS[sourceKey]
            ?: return fail(source.id, sourceKey, ERROR_SOURCE_UNSUPPORTED)
        val startedAt = clock()
        val fetched = htmlFetcher.fetch(definition.feedUrl)
        if (fetched is HtmlFetchResult.Failure) {
            return fail(source.id, sourceKey, "FETCH_${fetched.code.name}", startedAt)
        }

        val document = (fetched as HtmlFetchResult.Success).document
        val parsed = feedParser.parse(
            document = document,
            expectedHost = definition.host,
            allowedImageHosts = definition.allowedImageHosts,
        )
        if (parsed is SecretReleaseFeedResult.Failure) {
            return fail(source.id, sourceKey, ERROR_INVALID_FEED, startedAt)
        }
        val feed = parsed as SecretReleaseFeedResult.Success

        val chapters = feed.chapters
            .filterNot { mangaRepository.isUrlTracked(it.url) }
            .map { chapter ->
                DiscoveredChapter(
                    sourceChapterKey = chapter.sourceKey,
                    label = chapter.label,
                    chapterKind = "SPECIAL",
                    normalizedNumber = null,
                    url = chapter.url,
                    publishedAtEpochMillis = chapter.publishedAtEpochMillis,
                )
            }
        val latestChapter = feed.chapters.firstOrNull()
        val homeCoverUrl = if (latestChapter != null && definition.homePageUrl != null) {
            val homeFetch = htmlFetcher.fetch(definition.homePageUrl)
            if (homeFetch is HtmlFetchResult.Success) {
                val homePage = mundoHentaiHomePageParser.parse(homeFetch.document)
                if (homePage is MundoHentaiHomePageResult.Success) {
                    homePage.posts.firstOrNull { it.url == latestChapter.url }?.coverUrl
                } else {
                    null
                }
            } else {
                null
            }
        } else {
            null
        }
        val latestCoverUrl = homeCoverUrl
            ?: latestChapter?.url?.let(feed.itemImageUrls::get)
            ?: feed.channelImageUrl
        val finishedAt = clock()
        val attempt = CheckAttempt(
            id = idGenerator(),
            mangaId = source.id,
            trigger = CHECK_TRIGGER,
            startedAtEpochMillis = startedAt,
            finishedAtEpochMillis = finishedAt,
            outcome = OUTCOME_SUCCESS,
            errorCode = null,
        )
        val syncResult = mangaRepository.recordSecretSiteCheck(
            mangaId = source.id,
            snapshot = ValidatedChapterSnapshot.fromVerifiedLatestChapterWindow(
                chapters = chapters,
                isLatestChapterKnown = true,
            ),
            attempt = attempt,
            latestCoverUrl = latestCoverUrl,
        )
        return SecretSiteCheckResult(sourceKey, syncResult.newChapterIds.size)
    }

    private suspend fun fail(
        mangaId: String,
        sourceKey: String,
        errorCode: String,
        startedAt: Long = clock(),
    ): SecretSiteCheckResult {
        mangaRepository.recordSecretSiteFailure(
            mangaId = mangaId,
            attempt = CheckAttempt(
                id = idGenerator(),
                mangaId = mangaId,
                trigger = CHECK_TRIGGER,
                startedAtEpochMillis = startedAt,
                finishedAtEpochMillis = clock(),
                outcome = OUTCOME_FAILURE,
                errorCode = errorCode,
            ),
        )
        return SecretSiteCheckResult(sourceKey, newChapterCount = 0, failureCode = errorCode)
    }

    private data class SiteDefinition(
        val host: String,
        val feedUrl: String,
        val allowedImageHosts: Set<String>,
        val homePageUrl: String? = null,
    )

    private companion object {
        const val CHECK_TRIGGER = "SECRET_SITE"
        const val OUTCOME_SUCCESS = "SUCCESS"
        const val OUTCOME_FAILURE = "FAILURE"
        const val ERROR_SOURCE_MISSING = "SOURCE_MISSING"
        const val ERROR_SOURCE_UNSUPPORTED = "SOURCE_UNSUPPORTED"
        const val ERROR_INVALID_FEED = "INVALID_FEED"
        val SITE_DEFINITIONS = mapOf(
            "bakai" to SiteDefinition(
                host = "bakai.org",
                feedUrl = "https://bakai.org/rss/1-bakai.xml/",
                allowedImageHosts = setOf("bakai.org", "img.bakai.org"),
            ),
            "mundo-hentai" to SiteDefinition(
                host = "mundohentaioficial.com",
                feedUrl = "https://mundohentaioficial.com/feed/",
                allowedImageHosts = setOf("mundohentaioficial.com"),
                homePageUrl = "https://mundohentaioficial.com/",
            ),
        )
    }
}
