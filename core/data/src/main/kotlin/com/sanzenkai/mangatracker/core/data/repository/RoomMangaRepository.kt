package com.sanzenkai.mangatracker.core.data.repository

import androidx.room.withTransaction
import com.sanzenkai.mangatracker.core.data.local.MangaTrackerDatabase
import com.sanzenkai.mangatracker.core.data.local.entity.ChapterEntity
import com.sanzenkai.mangatracker.core.data.local.entity.MangaLibraryRow
import com.sanzenkai.mangatracker.core.data.local.entity.MangaEntity
import com.sanzenkai.mangatracker.core.data.local.entity.MonitoringSettingsEntity
import com.sanzenkai.mangatracker.core.data.local.entity.PendingChapterNotificationEntity
import com.sanzenkai.mangatracker.core.data.local.entity.ReadingHistoryEntity
import com.sanzenkai.mangatracker.core.data.local.entity.ReadingStateEntity
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.CheckAttemptRetention
import com.sanzenkai.mangatracker.core.domain.model.ChapterSyncResult
import com.sanzenkai.mangatracker.core.domain.model.DiscoveredChapter
import com.sanzenkai.mangatracker.core.domain.model.DemonicEvolutionChapterNumber
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaMetadataUpdate
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupSnapshot
import com.sanzenkai.mangatracker.core.domain.model.MangaRegistrationResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceReplacementResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceUpdate
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import com.sanzenkai.mangatracker.core.domain.model.MonitoringProblemSignals
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.MonitoringStatusReactivationResult
import com.sanzenkai.mangatracker.core.domain.model.ReadingAction
import com.sanzenkai.mangatracker.core.domain.model.ReadingActionOrigin
import com.sanzenkai.mangatracker.core.domain.model.ReadingHistoryEntry
import com.sanzenkai.mangatracker.core.domain.model.SiteConfiguration
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import com.sanzenkai.mangatracker.core.domain.model.normalizeChapterLabel
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaBackupRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class RoomMangaRepository(
    private val database: MangaTrackerDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : MangaRepository, SecretMangaRepository, SecretMangaBackupRepository {
    private val mangaDao = database.mangaDao()
    private val chapterDao = database.chapterDao()
    private val readingStateDao = database.readingStateDao()
    private val readingHistoryDao = database.readingHistoryDao()
    private val siteConfigurationDao = database.siteConfigurationDao()
    private val monitoringSettingsDao = database.monitoringSettingsDao()
    private val checkAttemptDao = database.checkAttemptDao()
    private val pendingChapterNotificationDao = database.pendingChapterNotificationDao()
    private val backupStore = RoomMangaBackupStore(database, idGenerator)

    override suspend fun createSecretBackupSnapshot(
        exportedAtEpochMillis: Long,
    ): MangaBackupSnapshot = backupStore.createSecretBackupSnapshot(exportedAtEpochMillis)

    override suspend fun restoreSecretBackup(snapshot: MangaBackupSnapshot) =
        backupStore.restoreSecretBackup(snapshot)

    override suspend fun createBackupSnapshot(exportedAtEpochMillis: Long): MangaBackupSnapshot =
        backupStore.createBackupSnapshot(exportedAtEpochMillis)

    override suspend fun restoreBackup(snapshot: MangaBackupSnapshot) =
        backupStore.restoreBackup(snapshot)

    override fun observeLibrary(): Flow<List<MangaSummary>> =
        combine(
            mangaDao.observeLibraryRows(isSecret = false),
            checkAttemptDao.observeMonitoringProblemSignals(),
        ) { rows, problemSignals ->
            rows.toSummaries(problemSignals, clock())
        }

    override fun observeSecretLibrary(): Flow<List<MangaSummary>> =
        combine(
            mangaDao.observeLibraryRows(isSecret = true),
            checkAttemptDao.observeMonitoringProblemSignals(),
        ) { rows, problemSignals ->
            rows.toSummaries(problemSignals, clock())
        }

    override fun observeManga(mangaId: String): Flow<Manga?> =
        mangaDao.observeById(mangaId).map { it?.toDomain() }

    override fun observeSecretManga(mangaId: String): Flow<Manga?> =
        mangaDao.observeSecretById(mangaId).map { it?.toDomain() }

    override fun observeSecretSites(): Flow<List<Manga>> =
        mangaDao.observeSecretSites().map { rows -> rows.map { it.toDomain() } }

    override fun observeSecretMonitoringSettings(mangaId: String): Flow<MonitoringSettings?> =
        mangaDao.observeSecretById(mangaId).flatMapLatest { manga ->
            if (manga == null) flowOf(null) else {
                monitoringSettingsDao.observe(mangaId).map { it?.toDomain() }
            }
        }

    override fun observeSecretCheckAttempts(mangaId: String): Flow<List<CheckAttempt>> =
        mangaDao.observeSecretById(mangaId).flatMapLatest { manga ->
            if (manga == null) flowOf(emptyList()) else {
                checkAttemptDao.observeForManga(mangaId).map { attempts ->
                    attempts.map { it.toDomain() }
                }
            }
        }

    override suspend fun setMangaSecret(mangaId: String, isSecret: Boolean): Boolean =
        database.withTransaction {
            val updated = mangaDao.setSecret(
                mangaId = mangaId,
                isSecret = isSecret,
                updatedAtEpochMillis = clock(),
            ) > 0
            if (updated && isSecret) {
                monitoringSettingsDao.disableForManga(mangaId)
            }
            updated
        }

    override suspend fun setSecretChapterMuted(
        mangaId: String,
        chapterId: String,
        isMuted: Boolean,
    ): Boolean = chapterDao.setMuted(mangaId, chapterId, isMuted) > 0

    override suspend fun setSecretMangaMuted(mangaId: String, isMuted: Boolean): Boolean =
        mangaDao.setSecretMuted(mangaId, isMuted) > 0

    override suspend fun setSecretSiteMonitoringEnabled(siteKey: String, isEnabled: Boolean) {
        database.withTransaction {
            val site = mangaDao.getSecretSiteByKey(siteKey)
                ?: error("Secret site source is not available.")
            val current = monitoringSettingsDao.getByMangaId(site.id)
            monitoringSettingsDao.upsert(
                current?.copy(isEnabled = isEnabled)
                    ?: MonitoringSettingsEntity(
                        mangaId = site.id,
                        isEnabled = isEnabled,
                        lastAttemptAtEpochMillis = null,
                        lastSuccessAtEpochMillis = null,
                        lastOutcome = null,
                    ),
            )
        }
    }

    override suspend fun removeSecretSite(siteKey: String): Boolean =
        database.withTransaction {
            val site = mangaDao.getSecretSiteByKey(siteKey) ?: return@withTransaction false
            removeMangasInternal(listOf(site.id), includeSecrets = true) > 0
        }

    override suspend fun deleteAllSecretData(): Int = database.withTransaction {
        val secretIds = mangaDao.getSecretIds()
        if (secretIds.isEmpty()) return@withTransaction 0
        removeMangasInternal(secretIds, includeSecrets = true)
    }

    override suspend fun isUrlTracked(url: String): Boolean =
        url in mangaDao.getAllTrackedUrls()

    override suspend fun recordSecretSiteCheck(
        mangaId: String,
        snapshot: ValidatedChapterSnapshot,
        attempt: CheckAttempt,
        latestCoverUrl: String?,
    ): ChapterSyncResult {
        require(attempt.mangaId == mangaId && attempt.outcome == CHECK_OUTCOME_SUCCESS) {
            "A secret site snapshot requires its successful check attempt."
        }
        return database.withTransaction {
            check(mangaDao.getSecretById(mangaId)?.secretSiteKey != null) {
                "The requested secret site source is not available."
            }
            val syncResult = saveDiscoveredChaptersInternal(
                mangaId = mangaId,
                chapters = snapshot.chapters,
                detectedAtEpochMillis = attempt.finishedAtEpochMillis
                    ?: attempt.startedAtEpochMillis,
                forecastEligible = false,
                allowSecret = true,
            )
            latestCoverUrl?.let { coverUrl ->
                mangaDao.setSecretSiteCoverUrl(
                    mangaId = mangaId,
                    coverUrl = coverUrl,
                    updatedAtEpochMillis = attempt.finishedAtEpochMillis
                        ?: attempt.startedAtEpochMillis,
                )
            }
            recordCheckAttemptInternal(attempt)
            syncResult
        }
    }

    override suspend fun recordSecretSiteFailure(mangaId: String, attempt: CheckAttempt) {
        require(attempt.mangaId == mangaId && attempt.outcome != CHECK_OUTCOME_SUCCESS) {
            "A secret site failure requires a matching failed check attempt."
        }
        database.withTransaction {
            check(mangaDao.getSecretById(mangaId)?.secretSiteKey != null) {
                "The requested secret site source is not available."
            }
            recordCheckAttemptInternal(attempt)
        }
    }

    override suspend fun saveManga(manga: Manga) {
        mangaDao.upsert(manga.toEntity())
    }

    override suspend fun setCustomCoverUri(mangaId: String, uri: String?): Boolean =
        mangaDao.setCustomCoverUri(
            mangaId = mangaId,
            uri = uri,
            updatedAtEpochMillis = clock(),
        ) > 0

    override suspend fun fillMissingMangaMetadata(
        mangaId: String,
        metadata: MangaMetadataUpdate,
        updatedAtEpochMillis: Long,
    ): Boolean =
        mangaDao.fillMissingMetadata(
            mangaId = mangaId,
            title = metadata.title,
            originalCoverUrl = metadata.originalCoverUrl,
            seriesUrl = metadata.seriesUrl,
            updatedAtEpochMillis = updatedAtEpochMillis,
        ) > 0

    override suspend fun registerManga(
        manga: Manga,
        initialChapters: List<DiscoveredChapter>,
        detectedAtEpochMillis: Long,
        monitoringEnabled: Boolean,
    ): MangaRegistrationResult {
        require(initialChapters.isNotEmpty()) {
            "At least one known chapter is required to register a manga."
        }
        return database.withTransaction {
            val existing = findExistingManga(manga)
            if (existing != null) {
                if (existing.isSecret != manga.isSecret) {
                    mangaDao.setSecret(
                        mangaId = existing.id,
                        isSecret = manga.isSecret,
                        updatedAtEpochMillis = detectedAtEpochMillis,
                    )
                    if (manga.isSecret) {
                        monitoringSettingsDao.disableForManga(existing.id)
                    }
                }
                saveDiscoveredChaptersInternal(
                    mangaId = existing.id,
                    chapters = initialChapters,
                    detectedAtEpochMillis = detectedAtEpochMillis,
                    allowSecret = manga.isSecret,
                )
                return@withTransaction MangaRegistrationResult.AlreadyTracked(existing.id)
            }

            val insertRowId = mangaDao.insertIfMissing(manga.toEntity())
            if (insertRowId == -1L) {
                val duplicate = findExistingManga(manga)
                    ?: error("Manga insert conflicted without a matching existing record.")
                saveDiscoveredChaptersInternal(
                    mangaId = duplicate.id,
                    chapters = initialChapters,
                    detectedAtEpochMillis = detectedAtEpochMillis,
                    allowSecret = manga.isSecret,
                )
                return@withTransaction MangaRegistrationResult.AlreadyTracked(duplicate.id)
            }

            monitoringSettingsDao.upsert(
                MonitoringSettingsEntity(
                    mangaId = manga.id,
                    isEnabled = monitoringEnabled && !manga.isSecret,
                    lastAttemptAtEpochMillis = null,
                    lastSuccessAtEpochMillis = null,
                    lastOutcome = null,
                ),
            )

            val syncResult =
                saveDiscoveredChaptersInternal(
                    mangaId = manga.id,
                    chapters = initialChapters,
                    detectedAtEpochMillis = detectedAtEpochMillis,
                    allowSecret = manga.isSecret,
                )
            MangaRegistrationResult.Added(
                mangaId = manga.id,
                chapterCount = syncResult.newChapterIds.size,
            )
        }
    }

    override suspend fun updateMangaTrackingState(
        mangaId: String,
        status: MangaStatus,
        isFavorite: Boolean,
    ): Boolean = mangaDao.updateTrackingState(
        mangaId = mangaId,
        status = status.name,
        isFavorite = isFavorite,
        updatedAtEpochMillis = clock(),
    ) > 0

    override suspend fun updateMangaTrackingStates(
        mangaIds: Set<String>,
        status: MangaStatus?,
        isFavorite: Boolean?,
    ): Int {
        if (mangaIds.isEmpty() || (status == null && isFavorite == null)) return 0
        return database.withTransaction {
            mangaDao.updateTrackingStates(
                mangaIds = mangaIds.toList(),
                status = status?.name,
                isFavorite = isFavorite,
                updatedAtEpochMillis = clock(),
            )
        }
    }

    override suspend fun setMangaRating(mangaId: String, rating: Int?): Boolean {
        require(rating == null || rating in 1..5) {
            "A manga rating must be between 1 and 5."
        }
        return mangaDao.setRating(
            mangaId = mangaId,
            rating = rating,
            updatedAtEpochMillis = clock(),
        ) > 0
    }

    override suspend fun reactivateMonitoringForPausedOrCompleted():
        MonitoringStatusReactivationResult = database.withTransaction {
            val mangaIds = mangaDao.getIdsByStatuses(
                listOf(MangaStatus.PAUSED.name, MangaStatus.COMPLETED.name),
            )
            var reactivatedCount = 0
            mangaIds.forEach { mangaId ->
                val settings = monitoringSettingsDao.getByMangaId(mangaId)
                if (settings?.isEnabled != true) {
                    monitoringSettingsDao.upsert(
                        settings?.copy(isEnabled = true)
                            ?: MonitoringSettingsEntity(
                                mangaId = mangaId,
                                isEnabled = true,
                                lastAttemptAtEpochMillis = null,
                                lastSuccessAtEpochMillis = null,
                                lastOutcome = null,
                            ),
                    )
                    reactivatedCount++
                }
            }
            MonitoringStatusReactivationResult(
                mangaIdsToSchedule = mangaIds.toSet(),
                reactivatedCount = reactivatedCount,
            )
        }

    override suspend fun replaceMangaSource(
        mangaId: String,
        source: MangaSourceUpdate,
        snapshot: ValidatedChapterSnapshot,
        detectedAtEpochMillis: Long,
    ): MangaSourceReplacementResult {
        require(snapshot.chapters.isNotEmpty()) {
            "A source replacement requires at least one validated chapter."
        }
        require(snapshot.chapters.map(DiscoveredChapter::sourceChapterKey).distinct().size ==
            snapshot.chapters.size
        ) {
            "A source replacement cannot contain duplicate chapter keys."
        }
        val numberedChapterKeys = snapshot.chapters
            .filter { it.chapterKind == "NUMBERED" }
            .mapNotNull { it.normalizedNumber?.canonicalChapterNumber() }
        require(numberedChapterKeys.distinct().size == numberedChapterKeys.size) {
            "A source replacement cannot contain duplicate numbered chapters."
        }

        return database.withTransaction {
            if (mangaDao.getById(mangaId) == null) {
                return@withTransaction MangaSourceReplacementResult.MANGA_NOT_FOUND
            }
            val conflictingManga = mangaDao.findBySeries(source.normalizedDomain, source.seriesUrl)
                ?: mangaDao.findByEntryChapter(source.normalizedDomain, source.entryChapterUrl)
            if (conflictingManga != null && conflictingManga.id != mangaId) {
                return@withTransaction MangaSourceReplacementResult.SOURCE_ALREADY_TRACKED
            }

            val existingChapters = chapterDao.getAllForManga(mangaId)
            val chaptersByNumber = existingChapters
                .filter { it.chapterKind == "NUMBERED" }
                .mapNotNull { chapter ->
                    chapter.normalizedNumber?.canonicalChapterNumber()?.let { it to chapter }
                }
                .groupBy({ it.first }, { it.second })
            val consumedChapterIds = mutableSetOf<String>()
            val matchedChapters = snapshot.chapters.associateWith { discovered ->
                discovered.normalizedNumber
                    ?.takeIf { discovered.chapterKind == "NUMBERED" }
                    ?.canonicalChapterNumber()
                    ?.let(chaptersByNumber::get)
                    ?.firstOrNull { it.id !in consumedChapterIds }
                    ?.also { consumedChapterIds += it.id }
            }

            mangaDao.updateSource(
                mangaId = mangaId,
                normalizedDomain = source.normalizedDomain,
                seriesUrl = source.seriesUrl,
                entryChapterUrl = source.entryChapterUrl,
                updatedAtEpochMillis = detectedAtEpochMillis,
            )

            val occupiedKeys = (existingChapters.map { it.sourceChapterKey } +
                snapshot.chapters.map { it.sourceChapterKey }).toMutableSet()
            existingChapters.forEach { chapter ->
                var legacyKey: String
                do {
                    legacyKey = "$LEGACY_SOURCE_KEY_PREFIX${UUID.randomUUID()}"
                } while (!occupiedKeys.add(legacyKey))
                chapterDao.updateSourceChapterKey(chapter.id, legacyKey)
            }

            snapshot.chapters.forEach { discovered ->
                val matched = matchedChapters[discovered]
                if (matched != null) {
                    chapterDao.updateSourceMetadata(
                        chapterId = matched.id,
                        sourceChapterKey = discovered.sourceChapterKey,
                        label = normalizeChapterLabel(discovered.label, discovered.normalizedNumber),
                        chapterKind = discovered.chapterKind,
                        normalizedNumber = discovered.normalizedNumber,
                        url = discovered.url,
                        publishedAtEpochMillis = discovered.publishedAtEpochMillis,
                        previewImageUrl = discovered.previewImageUrl,
                    )
                } else {
                    val chapter = ChapterEntity(
                        id = idGenerator(),
                        mangaId = mangaId,
                        sourceChapterKey = discovered.sourceChapterKey,
                        label = normalizeChapterLabel(discovered.label, discovered.normalizedNumber),
                        chapterKind = discovered.chapterKind,
                        normalizedNumber = discovered.normalizedNumber,
                        url = discovered.url,
                        publishedAtEpochMillis = discovered.publishedAtEpochMillis,
                        firstDetectedAtEpochMillis = detectedAtEpochMillis,
                        notificationPostedAtEpochMillis = null,
                        previewImageUrl = discovered.previewImageUrl,
                    )
                    check(chapterDao.insertIfMissing(chapter) != -1L) {
                        "A chapter could not be inserted during source replacement."
                    }
                    readingStateDao.insertIfMissing(
                        ReadingStateEntity(
                            chapterId = chapter.id,
                            isRead = false,
                            changedAtEpochMillis = detectedAtEpochMillis,
                        ),
                    )
                }
            }
            MangaSourceReplacementResult.REPLACED
        }
    }

    override fun observeChapters(mangaId: String): Flow<List<TrackedChapter>> =
        chapterDao.observeForManga(mangaId, isSecret = false).map { chapters ->
            chapters.map { row ->
                row.chapter.toDomain(isRead = row.isRead)
            }
        }

    override fun observeSecretChapters(mangaId: String): Flow<List<TrackedChapter>> =
        chapterDao.observeForManga(mangaId, isSecret = true).map { chapters ->
            chapters.map { row -> row.chapter.toDomain(isRead = row.isRead) }
        }

    override fun observeRecentlyFoundChapters(
        sinceEpochMillis: Long,
    ): Flow<List<RecentlyFoundChapter>> =
        chapterDao.observeRecentlyFoundChapters(sinceEpochMillis).map { rows ->
            rows.map { row ->
                RecentlyFoundChapter(
                    chapterId = row.chapterId,
                    mangaId = row.mangaId,
                    mangaTitle = row.mangaTitle,
                    chapterLabel = row.chapterLabel,
                    chapterUrl = row.chapterUrl,
                    chapterKind = row.chapterKind,
                    normalizedNumber = row.normalizedNumber,
                    firstDetectedAtEpochMillis = row.firstDetectedAtEpochMillis,
                    isRead = row.isRead,
                )
            }
        }

    override fun observeUnreadCount(mangaId: String): Flow<Int> =
        chapterDao.observeUnreadCount(mangaId)

    override suspend fun saveFoundChapters(
        mangaId: String,
        snapshot: ValidatedChapterSnapshot,
        detectedAtEpochMillis: Long,
    ): ChapterSyncResult =
        database.withTransaction {
            saveDiscoveredChaptersInternal(mangaId, snapshot.chapters, detectedAtEpochMillis)
        }

    override suspend fun recordSuccessfulCheck(
        mangaId: String,
        snapshot: ValidatedChapterSnapshot,
        attempt: CheckAttempt,
        notificationChapterKeys: Set<String>?,
    ): ChapterSyncResult {
        require(attempt.mangaId == mangaId) {
            "The check attempt must belong to the manga being updated."
        }
        require(attempt.outcome == CHECK_OUTCOME_SUCCESS) {
            "Only successful checks can persist chapter snapshots."
        }
        val detectedAt = attempt.finishedAtEpochMillis ?: attempt.startedAtEpochMillis
        return database.withTransaction {
            val syncResult = saveDiscoveredChaptersInternal(
                mangaId = mangaId,
                chapters = snapshot.chapters,
                detectedAtEpochMillis = detectedAt,
                queueNotifications = true,
                forecastEligible = true,
                notificationChapterKeys = notificationChapterKeys,
            )
            recordCheckAttemptInternal(attempt)
            syncResult
        }
    }

    override suspend fun setChapterReadState(
        chapterId: String,
        action: ReadingAction,
        origin: ReadingActionOrigin,
        occurredAtEpochMillis: Long,
    ): Boolean =
        database.withTransaction {
            setChapterReadStateInternal(
                chapterId = chapterId,
                action = action,
                origin = origin,
                occurredAtEpochMillis = occurredAtEpochMillis,
            )
        }

    override suspend fun setChapterReadStates(
        chapterIds: List<String>,
        action: ReadingAction,
        origin: ReadingActionOrigin,
        occurredAtEpochMillis: Long,
    ): List<String> {
        val ids = chapterIds.filter(String::isNotBlank).distinct()
        if (ids.isEmpty()) return emptyList()

        return database.withTransaction {
            ids.filter { chapterId ->
                setChapterReadStateInternal(
                    chapterId = chapterId,
                    action = action,
                    origin = origin,
                    occurredAtEpochMillis = occurredAtEpochMillis,
                )
            }
        }
    }

    override suspend fun setMangaReadState(
        mangaIds: Set<String>,
        action: ReadingAction,
        origin: ReadingActionOrigin,
        occurredAtEpochMillis: Long,
    ): Int {
        val ids = mangaIds.filter(String::isNotBlank).distinct()
        if (ids.isEmpty()) return 0

        return database.withTransaction {
            val chapterIds = chapterDao.getIdsForMangaIds(ids)
            if (chapterIds.isEmpty()) return@withTransaction 0

            val isRead = action == ReadingAction.READ
            val currentStates = readingStateDao.getForChapters(chapterIds)
                .associateBy(ReadingStateEntity::chapterId)
            val changedChapterIds = chapterIds.filter { chapterId ->
                (currentStates[chapterId]?.isRead ?: false) != isRead
            }
            if (changedChapterIds.isEmpty()) return@withTransaction 0

            readingStateDao.upsertAll(
                changedChapterIds.map { chapterId ->
                    ReadingStateEntity(
                        chapterId = chapterId,
                        isRead = isRead,
                        changedAtEpochMillis = occurredAtEpochMillis,
                    )
                },
            )
            readingHistoryDao.insertAll(
                changedChapterIds.map { chapterId ->
                    ReadingHistoryEntity(
                        chapterId = chapterId,
                        action = action.name,
                        origin = origin.name,
                        occurredAtEpochMillis = occurredAtEpochMillis,
                    )
                },
            )
            if (isRead) pendingChapterNotificationDao.deleteForChapterIds(changedChapterIds)
            changedChapterIds.size
        }
    }

    override suspend fun removeMangas(mangaIds: Set<String>): Int {
        val ids = mangaIds.filter(String::isNotBlank).distinct()
        if (ids.isEmpty()) return 0

        return database.withTransaction {
            val normalIds = ids.filter { mangaDao.getById(it) != null }
            removeMangasInternal(normalIds, includeSecrets = false)
        }
    }

    override fun observeReadingHistory(chapterId: String): Flow<List<ReadingHistoryEntry>> =
        readingHistoryDao.observeForChapter(chapterId).map { entries ->
            entries.map { entry ->
                ReadingHistoryEntry(
                    id = entry.id,
                    chapterId = entry.chapterId,
                    action = ReadingAction.valueOf(entry.action),
                    origin = entry.origin,
                    occurredAtEpochMillis = entry.occurredAtEpochMillis,
                )
            }
        }

    override suspend fun markChapterNotificationPosted(
        chapterId: String,
        postedAtEpochMillis: Long,
    ): Boolean = database.withTransaction {
        val marked = chapterDao.markNotificationPosted(chapterId, postedAtEpochMillis) > 0
        pendingChapterNotificationDao.deleteForChapterId(chapterId)
        marked
    }

    override suspend fun getPendingChapterNotifications(mangaId: String): List<TrackedChapter> =
        chapterDao.getPendingNotificationChapters(mangaId).map { row ->
            row.chapter.toDomain(isRead = row.isRead)
        }

    override suspend fun saveSiteConfiguration(configuration: SiteConfiguration) {
        siteConfigurationDao.upsert(configuration.toEntity())
    }

    override suspend fun getSiteConfiguration(normalizedHost: String): SiteConfiguration? =
        siteConfigurationDao.getByHost(normalizedHost)?.toDomain()

    override fun observeMonitoringSettings(mangaId: String): Flow<MonitoringSettings?> =
        mangaDao.observeById(mangaId).flatMapLatest { manga ->
            if (manga == null) flowOf(null) else {
                monitoringSettingsDao.observe(mangaId).map { it?.toDomain() }
            }
        }

    override suspend fun saveMonitoringSettings(settings: MonitoringSettings) {
        check(mangaDao.getById(settings.mangaId) != null) {
            "Cannot save monitoring settings for unknown manga '${settings.mangaId}'."
        }
        monitoringSettingsDao.upsert(settings.toEntity())
    }

    override suspend fun setMonitoringEnabled(mangaId: String, isEnabled: Boolean) {
        database.withTransaction {
            check(mangaDao.getById(mangaId) != null) {
                "Cannot change monitoring settings for unknown manga '$mangaId'."
            }
            val current = monitoringSettingsDao.getByMangaId(mangaId)
            monitoringSettingsDao.upsert(
                current?.copy(isEnabled = isEnabled)
                    ?: MonitoringSettingsEntity(
                        mangaId = mangaId,
                        isEnabled = isEnabled,
                        lastAttemptAtEpochMillis = null,
                        lastSuccessAtEpochMillis = null,
                        lastOutcome = null,
                    ),
            )
        }
    }

    override fun observeCheckAttempts(mangaId: String): Flow<List<CheckAttempt>> =
        mangaDao.observeById(mangaId).flatMapLatest { manga ->
            if (manga == null) flowOf(emptyList()) else {
                checkAttemptDao.observeForManga(mangaId).map { attempts ->
                    attempts.map { attempt -> attempt.toDomain() }
                }
            }
        }

    override fun observeMonitoringProblem(mangaId: String): Flow<MonitoringProblemSignals> =
        mangaDao.observeById(mangaId).flatMapLatest { manga ->
            if (manga == null) flowOf(MonitoringProblemSignals.empty(mangaId)) else {
                checkAttemptDao.observeMonitoringProblemSignals(mangaId).map { signals ->
                    signals.firstOrNull() ?: MonitoringProblemSignals.empty(mangaId)
                }
            }
        }

    override suspend fun recordCheckAttempt(attempt: CheckAttempt) {
        database.withTransaction {
            check(mangaDao.getById(attempt.mangaId) != null) {
                "Cannot record a check attempt for unknown manga '${attempt.mangaId}'."
            }
            recordCheckAttemptInternal(attempt)
        }
    }

    private suspend fun recordCheckAttemptInternal(attempt: CheckAttempt) {
        checkAttemptDao.insert(attempt.toEntity())
        val current = monitoringSettingsDao.getByMangaId(attempt.mangaId)
        val attemptAt = attempt.finishedAtEpochMillis ?: attempt.startedAtEpochMillis
        val lastAttemptAt = current?.lastAttemptAtEpochMillis
            ?.let { maxOf(it, attemptAt) }
            ?: attemptAt
        val lastSuccessAt = if (attempt.outcome == CHECK_OUTCOME_SUCCESS) {
            current?.lastSuccessAtEpochMillis?.let { maxOf(it, attemptAt) } ?: attemptAt
        } else {
            current?.lastSuccessAtEpochMillis
        }
        monitoringSettingsDao.upsert(
            if (current != null) {
                current.copy(
                    lastAttemptAtEpochMillis = lastAttemptAt,
                    lastSuccessAtEpochMillis = lastSuccessAt,
                    lastOutcome = attempt.outcome,
                )
            } else {
                MonitoringSettingsEntity(
                    mangaId = attempt.mangaId,
                    isEnabled = false,
                    lastAttemptAtEpochMillis = lastAttemptAt,
                    lastSuccessAtEpochMillis = lastSuccessAt,
                    lastOutcome = attempt.outcome,
                )
            },
        )
        pruneCheckAttemptsInternal(attempt.mangaId)
    }

    private suspend fun pruneCheckAttemptsInternal(mangaId: String) {
        val attempts = checkAttemptDao.getForRetention(mangaId).map { it.toDomain() }
        val retainedIds = CheckAttemptRetention.retain(attempts).map(CheckAttempt::id)
        if (retainedIds.isNotEmpty()) {
            checkAttemptDao.deleteExceptForManga(mangaId, retainedIds)
        }
    }

    private suspend fun saveDiscoveredChaptersInternal(
        mangaId: String,
        chapters: List<DiscoveredChapter>,
        detectedAtEpochMillis: Long,
        queueNotifications: Boolean = false,
        forecastEligible: Boolean = false,
        notificationChapterKeys: Set<String>? = null,
        allowSecret: Boolean = false,
    ): ChapterSyncResult {
        val manga = if (allowSecret) mangaDao.getSecretById(mangaId) else mangaDao.getById(mangaId)
        check(manga != null) {
            "Cannot save chapters for unknown manga '$mangaId'."
        }

        val newChapterIds = mutableListOf<String>()
        chapters.forEach { discovered ->
            val existing = chapterDao.getBySourceKey(mangaId, discovered.sourceChapterKey)
                ?: DemonicEvolutionChapterNumber.fromUrl(discovered.url)?.let {
                    chapterDao.getByMangaAndUrl(mangaId, discovered.url)
                }
            if (existing != null) {
                chapterDao.updateMetadata(
                    chapterId = existing.id,
                    label = normalizeChapterLabel(discovered.label, discovered.normalizedNumber),
                    chapterKind = discovered.chapterKind,
                    normalizedNumber = discovered.normalizedNumber,
                    url = discovered.url,
                    publishedAtEpochMillis = discovered.publishedAtEpochMillis,
                    previewImageUrl = discovered.previewImageUrl,
                )
            } else {
                val newChapter = discovered.toEntity(
                    id = idGenerator(),
                    mangaId = mangaId,
                    firstDetectedAtEpochMillis = detectedAtEpochMillis,
                    isForecastEligible = forecastEligible,
                )
                val insertedRowId = chapterDao.insertIfMissing(newChapter)
                val persisted =
                    chapterDao.getBySourceKey(mangaId, discovered.sourceChapterKey)
                        ?: error("Chapter insert did not produce a persisted row.")

                if (insertedRowId == -1L) {
                    chapterDao.updateMetadata(
                        chapterId = persisted.id,
                        label = discovered.label,
                        chapterKind = discovered.chapterKind,
                        normalizedNumber = discovered.normalizedNumber,
                        url = discovered.url,
                        publishedAtEpochMillis = discovered.publishedAtEpochMillis,
                        previewImageUrl = discovered.previewImageUrl,
                    )
                } else {
                    readingStateDao.insertIfMissing(
                        ReadingStateEntity(
                            chapterId = persisted.id,
                            isRead = false,
                            changedAtEpochMillis = detectedAtEpochMillis,
                        ),
                    )
                    if (queueNotifications &&
                        (notificationChapterKeys == null ||
                            discovered.sourceChapterKey in notificationChapterKeys)
                    ) {
                        pendingChapterNotificationDao.insertIfMissing(
                            PendingChapterNotificationEntity(persisted.id),
                        )
                    }
                    newChapterIds += persisted.id
                }
            }
        }
        return ChapterSyncResult(newChapterIds)
    }

    private suspend fun setChapterReadStateInternal(
        chapterId: String,
        action: ReadingAction,
        origin: ReadingActionOrigin,
        occurredAtEpochMillis: Long,
    ): Boolean {
        check(chapterDao.getNormalById(chapterId) != null) {
            "Cannot change reading state for unknown chapter '$chapterId'."
        }

        val isRead = action == ReadingAction.READ
        val currentState = readingStateDao.get(chapterId)
        if ((currentState?.isRead ?: false) == isRead) return false

        readingStateDao.upsert(
            ReadingStateEntity(
                chapterId = chapterId,
                isRead = isRead,
                changedAtEpochMillis = occurredAtEpochMillis,
            ),
        )
        readingHistoryDao.insert(
            ReadingHistoryEntity(
                chapterId = chapterId,
                action = action.name,
                origin = origin.name,
                occurredAtEpochMillis = occurredAtEpochMillis,
            ),
        )
        if (isRead) pendingChapterNotificationDao.deleteForChapterId(chapterId)
        return true
    }

    private suspend fun removeMangasInternal(
        mangaIds: List<String>,
        includeSecrets: Boolean,
    ): Int {
        val ids = mangaIds.distinct().filter { mangaId ->
            mangaDao.getAnyById(mangaId)?.isSecret == includeSecrets
        }
        if (ids.isEmpty()) return 0

        readingHistoryDao.deleteForMangaIds(ids)
        readingStateDao.deleteForMangaIds(ids)
        chapterDao.deleteForMangaIds(ids)
        checkAttemptDao.deleteForMangaIds(ids)
        monitoringSettingsDao.deleteForMangaIds(ids)
        return if (includeSecrets) {
            mangaDao.deleteSecretByIds(ids)
        } else {
            mangaDao.deleteByIds(ids)
        }
    }

    private suspend fun findExistingManga(manga: Manga): MangaEntity? =
        manga.seriesUrl?.let { mangaDao.findBySeries(manga.normalizedDomain, it) }
            ?: mangaDao.findByEntryChapter(manga.normalizedDomain, manga.entryChapterUrl)

}

private const val LEGACY_SOURCE_KEY_PREFIX = "__manga_tracker_legacy__:"
private const val CHECK_OUTCOME_SUCCESS = "SUCCESS"

private fun String.canonicalChapterNumber(): String? =
    toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString()

private fun List<MangaLibraryRow>.toSummaries(
    problemSignals: List<MonitoringProblemSignals>,
    nowEpochMillis: Long,
): List<MangaSummary> {
    val signalsByMangaId = problemSignals.associateBy { it.mangaId }
    return map { row ->
        MangaSummary(
            id = row.id,
            title = row.title,
            originalCoverUrl = row.originalCoverUrl,
            customCoverUri = row.customCoverUri,
            siteConfigurationUrl = row.siteConfigurationUrl,
            normalizedDomain = row.normalizedDomain,
            latestChapterLabel = row.latestChapterLabel,
            latestChapterNumber = row.latestChapterNumber,
            latestChapterAtEpochMillis = row.latestChapterAtEpochMillis,
            unreadChapterCount = row.unreadChapterCount,
            newUnreadChapterCount = row.newUnreadChapterCount,
            monitoringEnabled = row.monitoringEnabled,
            lastAttemptAtEpochMillis = row.lastAttemptAtEpochMillis,
            lastSuccessAtEpochMillis = row.lastSuccessAtEpochMillis,
            lastOutcome = row.lastOutcome,
            isMonitoringProblem = row.monitoringEnabled &&
                signalsByMangaId[row.id]?.isProblem(nowEpochMillis) == true,
            latestSiteFailureErrorCode =
                signalsByMangaId[row.id]?.latestSiteFailureErrorCode,
            status = MangaStatus.valueOf(row.status),
            isFavorite = row.isFavorite,
            rating = row.rating,
            isSecret = row.isSecret,
            secretSiteKey = row.secretSiteKey,
            isMuted = row.isMuted,
        )
    }
}
