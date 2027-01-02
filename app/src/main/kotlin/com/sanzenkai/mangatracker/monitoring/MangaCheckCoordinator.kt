package com.sanzenkai.mangatracker.monitoring

import android.util.Log
import android.database.sqlite.SQLiteException
import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchFailureCode
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.DiscoveredChapter
import com.sanzenkai.mangatracker.core.domain.model.DemonicEvolutionChapterNumber
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaMetadataUpdate
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import com.sanzenkai.mangatracker.core.domain.model.calculateLatestChapterDelta
import com.sanzenkai.mangatracker.core.domain.model.orderDiscoveredChaptersNewestFirst
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.NoOpSiteProblemNotificationRepository
import com.sanzenkai.mangatracker.core.domain.repository.SiteProblemNotificationRepository
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.parser.api.ParsedSitePage
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.core.parser.engine.MANUAL_PARSER_ID
import com.sanzenkai.mangatracker.core.parser.engine.ManualConfigurationDecodeResult
import com.sanzenkai.mangatracker.core.parser.engine.ManualSiteConfigurationCodec
import com.sanzenkai.mangatracker.core.parser.engine.SiteDiscoveryEngine
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelConfiguration
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelConfigurationCodec
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelConfigurationDecodeResult
import com.sanzenkai.mangatracker.notifications.ChapterNotificationPublisher
import com.sanzenkai.mangatracker.notifications.NoOpChapterNotificationPublisher
import com.sanzenkai.mangatracker.notifications.NoOpPendingChapterNotificationScheduler
import com.sanzenkai.mangatracker.notifications.PendingChapterNotificationDelivery
import com.sanzenkai.mangatracker.notifications.PendingChapterNotificationScheduler
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import com.sanzenkai.mangatracker.ui.discovery.toDiscoveredChapter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException

private data class ChapterSyncPlan(
    val chapters: List<DiscoveredChapter>,
    val notificationChapterKeys: Set<String>? = null,
)

class MangaCheckCoordinator(
    private val mangaRepository: MangaRepository,
    private val htmlFetcher: HtmlDocumentFetcher,
    private val discoveryEngine: SiteDiscoveryEngine,
    private val clock: () -> Long = System::currentTimeMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val parserDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val minimumSameHostRequestIntervalMillis: Long = DEFAULT_HOST_REQUEST_INTERVAL_MILLIS,
    private val notificationPublisher: ChapterNotificationPublisher = NoOpChapterNotificationPublisher,
    private val siteProblemNotificationRepository: SiteProblemNotificationRepository =
        NoOpSiteProblemNotificationRepository,
    private val quietHoursProvider: suspend () -> QuietHours = { QuietHours.DISABLED },
    private val pendingChapterNotificationScheduler: PendingChapterNotificationScheduler =
        NoOpPendingChapterNotificationScheduler,
) {
    private val pendingChapterNotificationDelivery =
        PendingChapterNotificationDelivery(
            mangaRepository,
            notificationPublisher,
            siteProblemNotificationRepository,
        )

    private val mangaLocks = ConcurrentHashMap<String, Mutex>()
    private val hostLocks = ConcurrentHashMap<String, Mutex>()
    private val lastHostRequestAt = ConcurrentHashMap<String, Long>()

    init {
        require(minimumSameHostRequestIntervalMillis >= 0)
    }

    suspend fun check(
        mangaId: String,
        trigger: String,
        requireMonitoringEnabled: Boolean,
    ): MangaCheckResult = mangaLocks.computeIfAbsent(mangaId) { Mutex() }.withLock {
        val manga = try {
            mangaRepository.observeManga(mangaId).first()
        } catch (error: SQLiteException) {
            Log.e(TAG, "Could not load manga from local storage.", error)
            return@withLock MangaCheckResult.Failure(
                mangaId = mangaId,
                normalizedHost = null,
                errorCode = ERROR_LOCAL_STORAGE,
                message = localizedMessage(
                    english = "The manga could not be loaded from local storage.",
                    portugueseBrazilian = "Não foi possível carregar o mangá do armazenamento local.",
                ),
                retryable = true,
            )
        } ?: return@withLock MangaCheckResult.Skipped(
            mangaId,
            localizedMessage("The manga is no longer in the library.", "O mangá não está mais cadastrado."),
        )

        if (requireMonitoringEnabled && !isMonitoringEnabled(mangaId)) {
            return@withLock MangaCheckResult.Skipped(
                mangaId,
                localizedMessage(
                    "Automatic chapter checks are paused.",
                    "A busca automática de capítulos está pausada.",
                ),
            )
        }

        if (
            requireMonitoringEnabled &&
            trigger == TRIGGER_AUTOMATIC &&
            isAutomaticVerificationCooldownActive(mangaId, clock())
        ) {
            return@withLock MangaCheckResult.Skipped(
                mangaId,
                localizedMessage(
                    "Automatic checks for this manga are temporarily reduced after the site blocked automatic verification.",
                    "As buscas automáticas deste mangá foram reduzidas temporariamente após o site bloquear a verificação automática.",
                ),
            )
        }

        val startedAt = clock()
        try {
            waitForHostSlot(manga.normalizedDomain)
            if (requireMonitoringEnabled && !isMonitoringEnabled(mangaId)) {
                return@withLock MangaCheckResult.Skipped(
                    mangaId,
                    localizedMessage(
                        "Automatic chapter checks were paused before the request.",
                        "A busca automática de capítulos foi pausada antes da solicitação.",
                    ),
                )
            }

            val manualConfiguration = loadManualConfiguration(manga.normalizedDomain)
            val selectedModelId = loadSelectedModelId(manga.normalizedDomain)
            val checkUrl = if (manualConfiguration != null) {
                manga.entryChapterUrl
            } else {
                manga.seriesUrl
                    ?.takeIf { DomainNormalizer.normalizedHostFromUrl(it) == manga.normalizedDomain }
                    ?: manga.entryChapterUrl
            }
            val fetched = try {
                htmlFetcher.fetch(checkUrl)
            } catch (_: JSONException) {
                return@withLock recordParserException(
                    mangaId = mangaId,
                    normalizedHost = manga.normalizedDomain,
                    trigger = trigger,
                    startedAt = startedAt,
                )
            } catch (_: IllegalArgumentException) {
                return@withLock recordParserException(
                    mangaId = mangaId,
                    normalizedHost = manga.normalizedDomain,
                    trigger = trigger,
                    startedAt = startedAt,
                )
            }
            when (fetched) {
                is HtmlFetchResult.Failure -> recordFailure(
                    mangaId = mangaId,
                    normalizedHost = manga.normalizedDomain,
                    trigger = trigger,
                    startedAt = startedAt,
                    errorCode = fetched.code.name,
                    message = fetched.reason,
                    retryable = fetched.code.isRetryable(),
                )
                is HtmlFetchResult.Success -> {
                    val fetchedHost = DomainNormalizer.normalizedHostFromUrl(fetched.document.pageUrl)
                    if (fetchedHost != manga.normalizedDomain) {
                        return@withLock recordFailure(
                            mangaId = mangaId,
                            normalizedHost = manga.normalizedDomain,
                            trigger = trigger,
                            startedAt = startedAt,
                            errorCode = ERROR_HOST_MISMATCH,
                            message = localizedMessage(
                                "The fetched page's domain no longer matches the tracked manga.",
                                "O domínio da página obtida não corresponde mais ao mangá acompanhado.",
                            ),
                            retryable = false,
                        )
                    }

                    val parsed = try {
                        withContext(parserDispatcher) {
                            discoveryEngine.discover(
                                document = fetched.document,
                                manualConfiguration = manualConfiguration,
                                selectedModelId = selectedModelId,
                            )
                        }
                    } catch (_: JSONException) {
                        return@withLock recordParserException(
                            mangaId = mangaId,
                            normalizedHost = manga.normalizedDomain,
                            trigger = trigger,
                            startedAt = startedAt,
                        )
                    } catch (_: IllegalArgumentException) {
                        return@withLock recordParserException(
                            mangaId = mangaId,
                            normalizedHost = manga.normalizedDomain,
                            trigger = trigger,
                            startedAt = startedAt,
                        )
                    }
                    when (parsed) {
                        is SiteParseResult.Success -> {
                            val page = parsed.page
                            if (requireMonitoringEnabled && !isMonitoringEnabled(mangaId)) {
                                return@withLock MangaCheckResult.Skipped(
                                    mangaId,
                                    localizedMessage(
                                        "Automatic chapter checks were paused before saving metadata.",
                                        "A busca automática de capítulos foi pausada antes de salvar os metadados.",
                                    ),
                                )
                            }
                            val metadataUpdated = mangaRepository.fillMissingMangaMetadata(
                                mangaId = mangaId,
                                metadata = MangaMetadataUpdate(
                                    title = page.title?.trim()?.takeIf(String::isNotEmpty),
                                    originalCoverUrl = page.originalCoverUrl
                                        ?.trim()
                                        ?.takeIf { it.isNotEmpty() &&
                                            DomainNormalizer.normalizedHostFromUrl(it) != null
                                        },
                                    seriesUrl = page.seriesUrl
                                        ?.trim()
                                        ?.takeIf {
                                            DomainNormalizer.normalizedHostFromUrl(it) ==
                                                manga.normalizedDomain
                                        },
                                ),
                                updatedAtEpochMillis = clock(),
                            )
                            val mangaForNotifications = if (metadataUpdated) {
                                mangaRepository.observeManga(mangaId).first() ?: manga
                            } else {
                                manga
                            }
                            val chapterSyncPlan = when {
                                page.isChapterListComplete && !page.isLatestChapterKnown ->
                                    ChapterSyncPlan(
                                        chapters = orderDiscoveredChaptersNewestFirst(
                                            (page.chapters + listOfNotNull(page.currentChapter))
                                                .map { it.toDiscoveredChapter() },
                                        ),
                                    )
                                page.isLatestChapterKnown ->
                                    findLatestChapterSyncPlan(manga, page)
                                else -> null
                            }
                            if (chapterSyncPlan == null) {
                                recordFailure(
                                    mangaId = mangaId,
                                    normalizedHost = manga.normalizedDomain,
                                    trigger = trigger,
                                    startedAt = startedAt,
                                    errorCode = MANGA_CHECK_ERROR_INCOMPLETE_CHAPTER_LIST,
                                    message = localizedMessage(
                                        "The chapter list is incomplete; saved chapters were not changed.",
                                        "A lista de capítulos está incompleta; os capítulos salvos não foram alterados.",
                                    ),
                                    retryable = false,
                                )
                            } else {
                                if (requireMonitoringEnabled && !isMonitoringEnabled(mangaId)) {
                                    return@withLock MangaCheckResult.Skipped(
                                        mangaId,
                                        localizedMessage(
                                            "Automatic chapter checks were paused before saving the result.",
                                            "A busca automática de capítulos foi pausada antes de salvar o resultado.",
                                        ),
                                    )
                                }
                                val chapters = chapterSyncPlan.chapters
                                val finishedAt = clock()
                                val attempt = CheckAttempt(
                                    id = idGenerator(),
                                    mangaId = mangaId,
                                    trigger = trigger,
                                    startedAtEpochMillis = startedAt,
                                    finishedAtEpochMillis = finishedAt,
                                    outcome = OUTCOME_SUCCESS,
                                    errorCode = null,
                                )
                                val syncResult = mangaRepository.recordSuccessfulCheck(
                                    mangaId = mangaId,
                                    snapshot = if (page.isLatestChapterKnown) {
                                        ValidatedChapterSnapshot.fromVerifiedLatestChapterWindow(
                                            chapters = chapters,
                                            isLatestChapterKnown = page.isLatestChapterKnown,
                                        )
                                    } else {
                                        ValidatedChapterSnapshot.fromParserSuccess(
                                            chapters = chapters,
                                            isComplete = true,
                                        )
                                    },
                                    attempt = attempt,
                                    notificationChapterKeys =
                                        chapterSyncPlan.notificationChapterKeys,
                                )
                                try {
                                    pendingChapterNotificationDelivery
                                        .clearPendingSiteProblem(mangaId)
                                } catch (error: IOException) {
                                    Log.e(TAG, "Could not clear the resolved site alert from the queue.", error)
                                }
                                notificationPublisher.clearSiteMonitoringProblem(mangaId)
                                publishPendingChapterNotifications(
                                    manga = mangaForNotifications,
                                    postedAtEpochMillis = finishedAt,
                                )
                                MangaCheckResult.Success(
                                    mangaId = mangaId,
                                    normalizedHost = manga.normalizedDomain,
                                    newChapterCount = syncResult.newChapterIds.size,
                                    checkedAtEpochMillis = finishedAt,
                                )
                            }
                        }
                        is SiteParseResult.RequiresConfiguration -> recordFailure(
                            mangaId = mangaId,
                            normalizedHost = manga.normalizedDomain,
                            trigger = trigger,
                            startedAt = startedAt,
                            errorCode = parsed.issue.name,
                            message = parsed.reason,
                            retryable = false,
                        )
                        is SiteParseResult.Failure -> recordFailure(
                            mangaId = mangaId,
                            normalizedHost = manga.normalizedDomain,
                            trigger = trigger,
                            startedAt = startedAt,
                            errorCode = parsed.issue.name,
                            message = parsed.reason,
                            retryable = false,
                        )
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: SQLiteException) {
            Log.e(TAG, "Could not save the local manga check.", error)
            MangaCheckResult.Failure(
                mangaId = mangaId,
                normalizedHost = manga.normalizedDomain,
                errorCode = ERROR_LOCAL_STORAGE,
                message = localizedMessage(
                    english = "The local check could not be saved.",
                    portugueseBrazilian = "Não foi possível salvar a verificação local.",
                ),
                retryable = true,
            )
        } catch (error: IllegalStateException) {
            recordFailure(
                mangaId = mangaId,
                normalizedHost = manga.normalizedDomain,
                trigger = trigger,
                startedAt = startedAt,
                errorCode = ERROR_CONFIGURATION,
                message = error.message ?: localizedMessage(
                    "The saved site configuration is invalid.",
                    "A configuração salva do site é inválida.",
                ),
                retryable = false,
            )
        }
    }

    private suspend fun findLatestChapterSyncPlan(
        manga: Manga,
        page: ParsedSitePage,
    ): ChapterSyncPlan? {
        val rawObservedChapters = orderDiscoveredChaptersNewestFirst(
            (page.chapters + listOfNotNull(page.currentChapter))
                .map { it.toDiscoveredChapter() },
        )
        if (rawObservedChapters.isEmpty()) return null

        val isDemonicEvolution =
            DemonicEvolutionChapterNumber.isSupportedHost(manga.normalizedDomain)
        val observedChapters = if (isDemonicEvolution) {
            rawObservedChapters.map { it.correctDemonicEvolutionMetadata() }
        } else {
            rawObservedChapters
        }
        val savedChapters = mangaRepository.observeChapters(manga.id).first()
        val comparisonChapters = if (isDemonicEvolution) {
            savedChapters.map { it.correctDemonicEvolutionMetadata() }
        } else {
            savedChapters
        }
        val chapterDelta = calculateLatestChapterDelta(observedChapters, comparisonChapters)
            ?: return null
        return if (isDemonicEvolution) {
            val savedKeys = comparisonChapters.mapTo(mutableSetOf()) {
                it.sourceChapterKey
            }
            val savedUrls = comparisonChapters.mapTo(mutableSetOf()) { it.url }
            val newChapterKeys = chapterDelta.mapTo(mutableSetOf()) {
                it.sourceChapterKey
            }
            ChapterSyncPlan(
                chapters = observedChapters.filter { chapter ->
                    chapter.sourceChapterKey in savedKeys ||
                        chapter.url in savedUrls ||
                        chapter.sourceChapterKey in newChapterKeys
                },
                notificationChapterKeys = newChapterKeys,
            )
        } else {
            ChapterSyncPlan(chapters = chapterDelta)
        }
    }

    private fun DiscoveredChapter.correctDemonicEvolutionMetadata(): DiscoveredChapter {
        val number = DemonicEvolutionChapterNumber.fromUrl(url) ?: return this
        return copy(
            label = localizedMessage("Chapter $number", "Capítulo $number"),
            chapterKind = "NUMBERED",
            normalizedNumber = number,
        )
    }

    private fun TrackedChapter.correctDemonicEvolutionMetadata(): TrackedChapter {
        val number = DemonicEvolutionChapterNumber.fromUrl(url) ?: return this
        return copy(
            label = localizedMessage("Chapter $number", "Capítulo $number"),
            chapterKind = "NUMBERED",
            normalizedNumber = number,
        )
    }

    private suspend fun isMonitoringEnabled(mangaId: String): Boolean =
        mangaRepository.observeMonitoringSettings(mangaId).first()?.isEnabled == true

    private suspend fun isAutomaticVerificationCooldownActive(
        mangaId: String,
        nowEpochMillis: Long,
    ): Boolean {
        val attempts = mangaRepository.observeCheckAttempts(mangaId).first()
        val latestSuccessAt = attempts.asSequence()
            .filter { it.outcome == OUTCOME_SUCCESS }
            .map { it.finishedAtEpochMillis ?: it.startedAtEpochMillis }
            .maxOrNull()
        val latestVerificationBlockAt = attempts.asSequence()
            .filter {
                it.outcome == OUTCOME_FAILURE &&
                    it.errorCode == MANGA_CHECK_ERROR_AUTOMATIC_VERIFICATION_BLOCKED
            }
            .map { it.finishedAtEpochMillis ?: it.startedAtEpochMillis }
            .maxOrNull()
            ?: return false

        return (latestSuccessAt == null || latestVerificationBlockAt > latestSuccessAt) &&
            nowEpochMillis >= latestVerificationBlockAt &&
            nowEpochMillis - latestVerificationBlockAt < AUTOMATIC_VERIFICATION_COOLDOWN_MILLIS
    }

    private suspend fun publishPendingChapterNotifications(
        manga: Manga,
        postedAtEpochMillis: Long,
    ) {
        val quietHours = try {
            quietHoursProvider()
        } catch (error: IOException) {
            Log.e(TAG, "Could not read quiet hours; chapter notifications remain queued.", error)
            schedulePendingNotificationDelivery(NOTIFICATION_RETRY_DELAY_MILLIS)
            return
        }
        val now = Instant.ofEpochMilli(postedAtEpochMillis).atZone(ZoneId.systemDefault())
        val delayMillis = quietHours.delayUntilEndMillis(now)
        if (delayMillis > 0L) {
            schedulePendingNotificationDelivery(delayMillis)
            return
        }
        pendingChapterNotificationDelivery.deliverForManga(manga, postedAtEpochMillis)
    }

    private fun schedulePendingNotificationDelivery(delayMillis: Long) {
        try {
            pendingChapterNotificationScheduler.schedulePendingDelivery(delayMillis)
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not schedule pending chapter notification delivery.", error)
        }
    }

    private suspend fun waitForHostSlot(host: String) {
        if (minimumSameHostRequestIntervalMillis == 0L) return
        hostLocks.computeIfAbsent(host) { Mutex() }.withLock {
            val now = clock()
            val previousRequestAt = lastHostRequestAt[host]
            val waitMillis = previousRequestAt
                ?.let { minimumSameHostRequestIntervalMillis - (now - it) }
                ?.coerceAtLeast(0)
                ?: 0
            if (waitMillis > 0) delay(waitMillis)
            lastHostRequestAt[host] = clock()
        }
    }

    private suspend fun loadManualConfiguration(normalizedHost: String) =
        mangaRepository.getSiteConfiguration(normalizedHost)?.let { saved ->
            if (saved.parserId != MANUAL_PARSER_ID) return@let null
            if (saved.formatVersion != MANUAL_CONFIGURATION_FORMAT_VERSION) {
                throw IllegalStateException(
                    localizedMessage(
                        "The saved site configuration uses an unsupported format.",
                        "A configuração salva do site usa um formato incompatível.",
                    ),
                )
            }
            when (val decoded = ManualSiteConfigurationCodec.decode(saved.configJson)) {
                is ManualConfigurationDecodeResult.Failure ->
                    throw IllegalStateException(decoded.reason)
                is ManualConfigurationDecodeResult.Success -> {
                    if (decoded.configuration.normalizedHost != normalizedHost) {
                        throw IllegalStateException(
                            localizedMessage(
                                "The saved configuration's domain does not match the site.",
                                "O domínio da configuração salva não corresponde ao site.",
                            ),
                        )
                    }
                    decoded.configuration
                }
            }
        }

    private suspend fun loadSelectedModelId(normalizedHost: String): String? =
        mangaRepository.getSiteConfiguration(normalizedHost)?.let { saved ->
            val modelId = SiteParserModelConfigurationCodec.modelId(saved.parserId)
                ?: return@let null
            if (saved.formatVersion != SiteParserModelConfigurationCodec.FORMAT_VERSION) {
                throw IllegalStateException(
                    localizedMessage(
                        "The saved parser model uses an unsupported format.",
                        "O modelo de parser salvo usa um formato incompatível.",
                    ),
                )
            }
            when (val decoded = SiteParserModelConfigurationCodec.decode(saved.configJson)) {
                is SiteParserModelConfigurationDecodeResult.Failure ->
                    throw IllegalStateException(decoded.reason)
                is SiteParserModelConfigurationDecodeResult.Success -> {
                    val configuration: SiteParserModelConfiguration = decoded.configuration
                    if (configuration.normalizedHost != normalizedHost ||
                        configuration.modelId != modelId
                    ) {
                        throw IllegalStateException(
                            localizedMessage(
                                "The saved parser model does not match this domain.",
                                "O modelo de parser salvo não corresponde a este domínio.",
                            ),
                        )
                    }
                    modelId
                }
            }
        }

    private suspend fun recordFailure(
        mangaId: String,
        normalizedHost: String,
        trigger: String,
        startedAt: Long,
        errorCode: String,
        message: String,
        retryable: Boolean,
    ): MangaCheckResult.Failure {
        val finishedAt = clock()
        val outcome = if (errorCode == MANGA_CHECK_ERROR_INCOMPLETE_CHAPTER_LIST) {
            MANGA_CHECK_OUTCOME_INCOMPLETE_LIST
        } else {
            OUTCOME_FAILURE
        }
        try {
            mangaRepository.recordCheckAttempt(
                CheckAttempt(
                    id = idGenerator(),
                    mangaId = mangaId,
                    trigger = trigger,
                    startedAtEpochMillis = startedAt,
                    finishedAtEpochMillis = finishedAt,
                    outcome = outcome,
                    errorCode = errorCode,
                ),
            )
        } catch (error: SQLiteException) {
            Log.e(TAG, "Could not record the manga check failure.", error)
            return MangaCheckResult.Failure(
                mangaId = mangaId,
                normalizedHost = normalizedHost,
                errorCode = ERROR_LOCAL_STORAGE,
                message = localizedMessage(
                    english = "The check failed and its outcome could not be saved locally.",
                    portugueseBrazilian = "A verificação falhou e não foi possível salvar o resultado localmente.",
                ),
                retryable = true,
            )
        }
        try {
            notifySiteMonitoringProblemIfNeeded(mangaId)
        } catch (error: SQLiteException) {
            Log.e(TAG, "Could not read the site's monitoring problem status.", error)
        } catch (error: IOException) {
            Log.e(TAG, "Could not save the site's monitoring notification state.", error)
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied posting the site monitoring problem notification.", error)
        }
        return MangaCheckResult.Failure(
            mangaId = mangaId,
            normalizedHost = normalizedHost,
            errorCode = errorCode,
            message = message,
            retryable = retryable,
        )
    }

    private suspend fun recordParserException(
        mangaId: String,
        normalizedHost: String,
        trigger: String,
        startedAt: Long,
    ): MangaCheckResult.Failure {
        return recordFailure(
            mangaId = mangaId,
            normalizedHost = normalizedHost,
            trigger = trigger,
            startedAt = startedAt,
            errorCode = MANGA_CHECK_ERROR_PARSER_EXCEPTION,
            message = localizedMessage(
                english = "The manga page could not be parsed.",
                portugueseBrazilian = "Não foi possível interpretar a página do mangá.",
            ),
            retryable = false,
        )
    }

    private suspend fun notifySiteMonitoringProblemIfNeeded(mangaId: String) {
        if (!isMonitoringEnabled(mangaId)) return

        val signals = mangaRepository.observeMonitoringProblem(mangaId).first()
        if (!signals.isProblem(clock())) return
        val episodeId = signals.episodeId ?: return
        val manga = mangaRepository.observeManga(mangaId).first() ?: return
        if (!notificationPublisher.canPostSiteProblemNotifications()) return
        val quietHours = try {
            quietHoursProvider()
        } catch (error: IOException) {
            Log.e(TAG, "Could not read quiet hours; the site alert remains queued.", error)
            enqueueSiteProblemNotification(mangaId, episodeId)
            schedulePendingNotificationDelivery(NOTIFICATION_RETRY_DELAY_MILLIS)
            return
        }
        val now = Instant.ofEpochMilli(clock()).atZone(ZoneId.systemDefault())
        val delayMillis = quietHours.delayUntilEndMillis(now)
        if (delayMillis > 0L) {
            enqueueSiteProblemNotification(mangaId, episodeId)
            schedulePendingNotificationDelivery(delayMillis)
            return
        }
        pendingChapterNotificationDelivery.deliverSiteProblem(manga, episodeId)
    }

    private suspend fun enqueueSiteProblemNotification(mangaId: String, episodeId: String) {
        try {
            siteProblemNotificationRepository.enqueuePendingEpisodeNotification(mangaId, episodeId)
        } catch (error: IOException) {
            Log.e(TAG, "Could not persist the pending site monitoring alert.", error)
        }
    }

    private fun HtmlFetchFailureCode.isRetryable(): Boolean =
        this == HtmlFetchFailureCode.NETWORK_ERROR ||
            this == HtmlFetchFailureCode.RATE_LIMITED ||
            this == HtmlFetchFailureCode.SERVER_ERROR

    private companion object {
        const val TAG = "MangaCheckCoordinator"
        const val OUTCOME_SUCCESS = "SUCCESS"
        const val OUTCOME_FAILURE = "FAILURE"
        const val ERROR_LOCAL_STORAGE = "LOCAL_STORAGE"
        const val ERROR_HOST_MISMATCH = "HOST_MISMATCH"
        const val ERROR_CONFIGURATION = "INVALID_SAVED_CONFIGURATION"
        const val TRIGGER_AUTOMATIC = "AUTOMATIC"
        const val MANUAL_CONFIGURATION_FORMAT_VERSION = 1
        const val NOTIFICATION_RETRY_DELAY_MILLIS = 5 * 60 * 1000L
        const val DEFAULT_HOST_REQUEST_INTERVAL_MILLIS = 2_000L
        const val AUTOMATIC_VERIFICATION_COOLDOWN_MILLIS = 24L * 60 * 60 * 1000
    }
}
