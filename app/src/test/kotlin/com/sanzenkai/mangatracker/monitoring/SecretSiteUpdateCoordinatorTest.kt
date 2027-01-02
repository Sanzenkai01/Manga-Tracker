package com.sanzenkai.mangatracker.monitoring

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchFailureCode
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.ChapterSyncResult
import com.sanzenkai.mangatracker.core.domain.model.DiscoveredChapter
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaRepository
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretSiteUpdateCoordinatorTest {
    @Test
    fun firstCheckSilentlyEstablishesBaselineAndLaterChecksOnlyAddUntrackedLinks() = runTest {
        val source = bakaiSource()
        val repository = RecordingSecretRepository(
            source = source,
            alreadyTrackedUrls = setOf("https://bakai.org/hentai/already-in-library/"),
        )
        val requests = mutableListOf<String>()
        val coordinator = SecretSiteUpdateCoordinator(
            mangaRepository = repository,
            htmlFetcher = HtmlDocumentFetcher { url ->
                requests += url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "application/rss+xml",
                        html = feed("bakai.org"),
                    ),
                )
            },
            clock = { 100L },
            idGenerator = { "attempt-${repository.attempts.size}" },
        )

        val firstCheck = coordinator.checkEnabledSources().single()
        val secondCheck = coordinator.checkEnabledSources().single()

        assertEquals("bakai", firstCheck.sourceKey)
        assertEquals(1, firstCheck.newChapterCount)
        assertEquals(0, secondCheck.newChapterCount)
        assertEquals(2, repository.snapshots.size)
        assertEquals(2, repository.snapshots.first().chapters.size)
        assertEquals(
            "https://bakai.org/hentai/new-release/",
            repository.snapshots.first().chapters.last().url,
        )
        assertEquals(
            "https://bakai.org/covers/new-release.jpg",
            repository.snapshots.first().chapters.last().previewImageUrl,
        )
        assertEquals(
            "https://bakai.org/covers/site-cover.jpg",
            repository.latestCoverUrls.first(),
        )
        assertEquals(2, repository.attempts.size)
        assertTrue(repository.failures.isEmpty())
        assertEquals(
            listOf(
                "https://bakai.org/rss/1-bakai.xml/",
                "https://bakai.org/rss/1-bakai.xml/",
            ),
            requests,
        )
    }

    @Test
    fun failedFetchDoesNotSaveAnEmptySnapshotOrErasePreviousReleases() = runTest {
        val repository = RecordingSecretRepository(bakaiSource())
        val coordinator = SecretSiteUpdateCoordinator(
            mangaRepository = repository,
            htmlFetcher = HtmlDocumentFetcher {
                HtmlFetchResult.Failure("Access is unavailable.", HtmlFetchFailureCode.ACCESS_BLOCKED)
            },
            clock = { 100L },
            idGenerator = { "failed-attempt" },
        )

        val result = coordinator.checkEnabledSources().single()

        assertEquals("FETCH_ACCESS_BLOCKED", result.failureCode)
        assertTrue(repository.snapshots.isEmpty())
        assertEquals(1, repository.failures.size)
        assertEquals("FAILURE", repository.failures.single().outcome)
    }

    @Test
    fun mundoHentaiKeepsSiteCoverSeparateAndMatchesPreviewsToEachRelease() = runTest {
        val source = Manga(
            id = "secret-site-mundo",
            title = "Mundo Hentai",
            originalCoverUrl = null,
            seriesUrl = "https://mundohentaioficial.com/",
            entryChapterUrl = "https://mundohentaioficial.com/",
            normalizedDomain = "mundohentaioficial.com",
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
            isSecret = true,
            secretSiteKey = "mundo-hentai",
        )
        val repository = RecordingSecretRepository(
            source = source,
            alreadyTrackedUrls = setOf(
                "https://mundohentaioficial.com/hentai/already-in-library/",
            ),
        )
        val requests = mutableListOf<String>()
        val coordinator = SecretSiteUpdateCoordinator(
            mangaRepository = repository,
            htmlFetcher = HtmlDocumentFetcher { url ->
                requests += url
                when (url) {
                    "https://mundohentaioficial.com/feed/" -> HtmlFetchResult.Success(
                        ParserDocument(
                            pageUrl = url,
                            contentType = "application/rss+xml",
                            html = feed("mundohentaioficial.com"),
                        ),
                    )
                    "https://mundohentaioficial.com/" -> HtmlFetchResult.Success(
                        ParserDocument(
                            pageUrl = url,
                            contentType = "text/html",
                            html = """
                                <div class="lista"><ul>
                                  <li><a href="https://mundohentaioficial.com/hentai/already-in-library/">
                                    <span class="thumb-imagem"><img src="/covers/existing.jpg"></span>
                                    <span class="thumb-titulo">Existing release</span>
                                  </a></li>
                                  <li><a href="https://mundohentaioficial.com/hentai/new-release/">
                                    <span class="thumb-imagem"><img src="/covers/new.jpg"></span>
                                    <span class="thumb-titulo">New release</span>
                                  </a></li>
                                </ul></div>
                            """.trimIndent(),
                        ),
                    )
                    else -> error("Only the configured public feed and home page may be fetched.")
                }
            },
            clock = { 100L },
            idGenerator = { "mundo-attempt" },
        )

        val result = coordinator.checkManually("mundo-hentai")

        assertEquals(1, result.newChapterCount)
        assertEquals(listOf("https://mundohentaioficial.com/feed/", "https://mundohentaioficial.com/"), requests)
        assertEquals(
            "https://mundohentaioficial.com/covers/site-cover.jpg",
            repository.latestCoverUrls.single(),
        )
        val previews = repository.snapshots.single().chapters.associate {
            it.url to it.previewImageUrl
        }
        assertEquals(
            mapOf(
                "https://mundohentaioficial.com/hentai/already-in-library/" to
                    "https://mundohentaioficial.com/covers/existing.jpg",
                "https://mundohentaioficial.com/hentai/new-release/" to
                    "https://mundohentaioficial.com/covers/new.jpg",
            ),
            previews,
        )
        assertTrue(repository.failures.isEmpty())
    }

    private class RecordingSecretRepository(
        private val source: Manga,
        alreadyTrackedUrls: Set<String> = emptySet(),
    ) : SecretMangaRepository {
        private val trackedUrls = alreadyTrackedUrls.toMutableSet()
        val snapshots = mutableListOf<ValidatedChapterSnapshot>()
        val attempts = mutableListOf<CheckAttempt>()
        val failures = mutableListOf<CheckAttempt>()
        val latestCoverUrls = mutableListOf<String?>()

        override fun observeSecretLibrary(): Flow<List<MangaSummary>> = flowOf(emptyList())

        override fun observeSecretManga(mangaId: String): Flow<Manga?> =
            flowOf(source.takeIf { it.id == mangaId })

        override fun observeSecretChapters(mangaId: String): Flow<List<TrackedChapter>> =
            flowOf(emptyList())

        override suspend fun setMangaSecret(mangaId: String, isSecret: Boolean) = false

        override suspend fun setSecretChapterMuted(
            mangaId: String,
            chapterId: String,
            isMuted: Boolean,
        ) = false

        override suspend fun setSecretMangaMuted(mangaId: String, isMuted: Boolean) = false

        override fun observeSecretSites(): Flow<List<Manga>> = flowOf(listOf(source))

        override fun observeSecretMonitoringSettings(mangaId: String): Flow<MonitoringSettings?> =
            flowOf(
                MonitoringSettings(
                    mangaId = mangaId,
                    isEnabled = true,
                    lastAttemptAtEpochMillis = null,
                    lastSuccessAtEpochMillis = null,
                    lastOutcome = null,
                ),
            )

        override fun observeSecretCheckAttempts(mangaId: String): Flow<List<CheckAttempt>> =
            flowOf(attempts + failures)

        override suspend fun setSecretSiteMonitoringEnabled(siteKey: String, isEnabled: Boolean) = Unit

        override suspend fun removeSecretSite(siteKey: String) = false

        override suspend fun deleteAllSecretData() = 0

        override suspend fun isUrlTracked(url: String) = url in trackedUrls

        override suspend fun recordSecretSiteCheck(
            mangaId: String,
            snapshot: ValidatedChapterSnapshot,
            attempt: CheckAttempt,
            latestCoverUrl: String?,
        ): ChapterSyncResult {
            snapshots += snapshot
            attempts += attempt
            latestCoverUrls += latestCoverUrl
            val newIds = snapshot.chapters.mapNotNull { chapter ->
                if (trackedUrls.add(chapter.url)) "chapter-${trackedUrls.size}" else null
            }
            return ChapterSyncResult(newIds)
        }

        override suspend fun recordSecretSiteFailure(mangaId: String, attempt: CheckAttempt) {
            failures += attempt
        }
    }

    private fun bakaiSource() = Manga(
        id = "secret-site-bakai",
        title = "Bakai",
        originalCoverUrl = null,
        seriesUrl = "https://bakai.org/",
        entryChapterUrl = "https://bakai.org/",
        normalizedDomain = "bakai.org",
        createdAtEpochMillis = 0L,
        updatedAtEpochMillis = 0L,
        isSecret = true,
        secretSiteKey = "bakai",
    )

    private fun feed(host: String) = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0"><channel>
          <title>Public releases</title>
          <image><url>https://$host/covers/site-cover.jpg</url></image>
          <item><title>Existing library item</title>
            <link>https://$host/hentai/already-in-library/</link>
            <enclosure url="https://$host/covers/existing.jpg" type="image/jpeg"/></item>
          <item><title>New release</title>
            <link>https://$host/hentai/new-release/</link>
            <enclosure url="https://$host/covers/new-release.jpg" type="image/jpeg"/></item>
        </channel></rss>
    """.trimIndent()
}
