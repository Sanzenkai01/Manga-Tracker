package com.sanzenkai.mangatracker.core.data.repository

import androidx.room.withTransaction
import com.sanzenkai.mangatracker.core.data.local.MangaTrackerDatabase
import com.sanzenkai.mangatracker.core.data.local.entity.CheckAttemptEntity
import com.sanzenkai.mangatracker.core.data.local.entity.MangaEntity
import com.sanzenkai.mangatracker.core.data.local.entity.ReadingHistoryEntity
import com.sanzenkai.mangatracker.core.data.local.entity.ReadingStateEntity
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.DemonicEvolutionChapterNumber
import com.sanzenkai.mangatracker.core.domain.model.CheckAttemptRetention
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupEntry
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupSnapshot
import com.sanzenkai.mangatracker.core.domain.model.ReadingAction
import com.sanzenkai.mangatracker.core.domain.model.ReadingHistoryEntry
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.normalizeChapterLabel
import com.sanzenkai.mangatracker.core.localization.localizedMessage

internal class RoomMangaBackupStore(
    private val database: MangaTrackerDatabase,
    private val idGenerator: () -> String,
) {
    private val mangaDao = database.mangaDao()
    private val chapterDao = database.chapterDao()
    private val readingStateDao = database.readingStateDao()
    private val readingHistoryDao = database.readingHistoryDao()
    private val siteConfigurationDao = database.siteConfigurationDao()
    private val monitoringSettingsDao = database.monitoringSettingsDao()
    private val checkAttemptDao = database.checkAttemptDao()

    suspend fun createBackupSnapshot(exportedAtEpochMillis: Long): MangaBackupSnapshot =
        database.withTransaction {
            val mangas = mangaDao.getAllForBackup().map { it.toDomain() }
            val chapters = chapterDao.getAllForBackup().map { row ->
                row.chapter.toDomain(isRead = row.isRead)
            }
            val mangaIdByChapterId = chapters.associate { it.id to it.mangaId }
            val historyByMangaId = readingHistoryDao.getAllForBackup()
                .map { entry ->
                    val mangaId = checkNotNull(mangaIdByChapterId[entry.chapterId]) {
                        "Reading history refers to an unknown chapter '${entry.chapterId}'."
                    }
                    mangaId to ReadingHistoryEntry(
                        id = entry.id,
                        chapterId = entry.chapterId,
                        action = ReadingAction.valueOf(entry.action),
                        origin = entry.origin,
                        occurredAtEpochMillis = entry.occurredAtEpochMillis,
                    )
                }
                .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            val chaptersByMangaId = chapters.groupBy(TrackedChapter::mangaId)
            val monitoringByMangaId = monitoringSettingsDao.getAllForBackup()
                .associate { it.mangaId to it.toDomain() }
            val attemptsByMangaId = checkAttemptDao.getAllForBackup()
                .map { it.toDomain() }
                .groupBy(CheckAttempt::mangaId)
                .mapValues { (_, attempts) -> CheckAttemptRetention.retain(attempts) }

            MangaBackupSnapshot(
                exportedAtEpochMillis = exportedAtEpochMillis,
                mangas = mangas.map { manga ->
                    MangaBackupEntry(
                        manga = manga,
                        chapters = chaptersByMangaId[manga.id].orEmpty(),
                        readingHistory = historyByMangaId[manga.id].orEmpty(),
                        monitoringSettings = monitoringByMangaId[manga.id],
                        checkAttempts = attemptsByMangaId[manga.id].orEmpty(),
                    )
                },
                siteConfigurations = siteConfigurationDao.getAllForBackup().map { it.toDomain() },
            )
        }

    suspend fun restoreBackup(snapshot: MangaBackupSnapshot) {
        validateBackupSnapshot(snapshot)
        database.withTransaction {
            val targetMangaIds = snapshot.mangas.associate { entry ->
                entry.manga.id to resolveBackupMangaId(entry.manga)
            }
            val targetChapterIds = mutableMapOf<String, String>()

            snapshot.mangas.forEach { entry ->
                val targetMangaId = checkNotNull(targetMangaIds[entry.manga.id])
                entry.chapters.forEach { backupChapter ->
                    val repairedChapter = backupChapter
                        .correctDemonicEvolutionMetadata(entry.manga)
                        .let { chapter ->
                            chapter.copy(
                                label = normalizeChapterLabel(
                                    chapter.label,
                                    chapter.normalizedNumber,
                                ),
                                isForecastEligible = chapter.isForecastEligible ||
                                    entry.wasFoundInSuccessfulCheck(chapter),
                            )
                        }
                    val existing = chapterDao.getBySourceKey(
                        mangaId = targetMangaId,
                        sourceChapterKey = repairedChapter.sourceChapterKey,
                    ) ?: DemonicEvolutionChapterNumber.fromUrl(repairedChapter.url)?.let {
                        chapterDao.getByMangaAndUrl(targetMangaId, repairedChapter.url)
                    }
                    val persistedChapter = if (existing != null) {
                        chapterDao.updateMetadata(
                            chapterId = existing.id,
                            label = normalizeChapterLabel(
                                repairedChapter.label,
                                repairedChapter.normalizedNumber,
                            ),
                            chapterKind = repairedChapter.chapterKind,
                            normalizedNumber = repairedChapter.normalizedNumber,
                            url = repairedChapter.url,
                            publishedAtEpochMillis = repairedChapter.publishedAtEpochMillis,
                        )
                        if (repairedChapter.isForecastEligible) {
                            chapterDao.markForecastEligible(existing.id)
                        }
                        existing
                    } else {
                        val chapterId = if (chapterDao.getById(repairedChapter.id) == null) {
                            repairedChapter.id
                        } else {
                            idGenerator()
                        }
                        check(chapterDao.getById(chapterId) == null) {
                            "A backup chapter ID conflicts with an existing chapter."
                        }
                        val importedChapter = repairedChapter.copy(
                            id = chapterId,
                            mangaId = targetMangaId,
                        )
                        check(chapterDao.insertIfMissing(importedChapter.toEntity()) != -1L) {
                            "A backup chapter could not be merged."
                        }
                        chapterDao.getBySourceKey(
                            mangaId = targetMangaId,
                            sourceChapterKey = repairedChapter.sourceChapterKey,
                        ) ?: error("A restored chapter was not persisted.")
                    }
                    targetChapterIds[backupChapter.id] = persistedChapter.id

                    if (existing == null) {
                        val changedAt = entry.readingHistory
                            .asSequence()
                            .filter { it.chapterId == backupChapter.id }
                            .maxOfOrNull { it.occurredAtEpochMillis }
                            ?: backupChapter.firstDetectedAtEpochMillis
                        readingStateDao.insertIfMissing(
                            ReadingStateEntity(
                                chapterId = persistedChapter.id,
                                isRead = backupChapter.isRead,
                                changedAtEpochMillis = changedAt,
                            ),
                        )
                    }
                }
            }

            val existingHistory = readingHistoryDao.getAllForBackup()
                .map(ReadingHistoryEntity::fingerprint)
                .toMutableSet()
            val historiesToInsert = snapshot.mangas.flatMap { entry ->
                entry.readingHistory.mapNotNull { history ->
                    val targetChapterId = checkNotNull(targetChapterIds[history.chapterId])
                    val imported = ReadingHistoryEntity(
                        chapterId = targetChapterId,
                        action = history.action.name,
                        origin = history.origin,
                        occurredAtEpochMillis = history.occurredAtEpochMillis,
                    )
                    imported.takeIf { existingHistory.add(it.fingerprint()) }
                }
            }
            if (historiesToInsert.isNotEmpty()) {
                readingHistoryDao.insertAllIfMissing(historiesToInsert)
            }

            val existingAttemptRows = checkAttemptDao.getAllForBackup()
            val existingAttemptFingerprints = existingAttemptRows
                .map(CheckAttemptEntity::fingerprint)
                .toMutableSet()
            val usedAttemptIds = existingAttemptRows.associate { it.id to it.fingerprint() }
                .toMutableMap()
            val attemptsToInsert = mutableListOf<CheckAttemptEntity>()
            snapshot.mangas.forEach { entry ->
                val targetMangaId = checkNotNull(targetMangaIds[entry.manga.id])
                entry.checkAttempts.forEach attemptLoop@{ attempt ->
                    val imported = attempt.copy(mangaId = targetMangaId)
                    val fingerprint = imported.fingerprint()
                    if (!existingAttemptFingerprints.add(fingerprint)) return@attemptLoop

                    val importedId = if (imported.id in usedAttemptIds) {
                        idGenerator().also { generatedId ->
                            check(generatedId !in usedAttemptIds) {
                                "A backup check-attempt ID conflicts with an existing attempt."
                            }
                        }
                    } else {
                        imported.id
                    }
                    usedAttemptIds[importedId] = fingerprint
                    attemptsToInsert += imported.copy(id = importedId).toEntity()
                }
            }
            if (attemptsToInsert.isNotEmpty()) {
                checkAttemptDao.insertAllIfMissing(attemptsToInsert)
            }
            targetMangaIds.values.distinct().forEach { mangaId ->
                pruneCheckAttempts(mangaId)
            }

            snapshot.mangas.forEach { entry ->
                val targetMangaId = checkNotNull(targetMangaIds[entry.manga.id])
                entry.monitoringSettings?.let { settings ->
                    monitoringSettingsDao.insertIfMissing(
                        settings.copy(mangaId = targetMangaId).toEntity(),
                    )
                }
            }
            snapshot.siteConfigurations.forEach { configuration ->
                siteConfigurationDao.insertIfMissing(configuration.toEntity())
            }
        }
    }

    private suspend fun resolveBackupMangaId(manga: Manga): String {
        val existingByIdentity = manga.seriesUrl
            ?.let { mangaDao.findBySeries(manga.normalizedDomain, it) }
            ?: mangaDao.findByEntryChapter(manga.normalizedDomain, manga.entryChapterUrl)
        existingByIdentity?.let { return it.id }

        val existingById = mangaDao.getById(manga.id)
        if (existingById != null) {
            require(existingById.matchesBackupIdentity(manga)) {
                "A backup manga ID conflicts with an unrelated saved manga."
            }
            return existingById.id
        }

        if (mangaDao.insertIfMissing(manga.toEntity()) != -1L) return manga.id

        val conflict = mangaDao.getById(manga.id)
            ?: manga.seriesUrl?.let { mangaDao.findBySeries(manga.normalizedDomain, it) }
            ?: mangaDao.findByEntryChapter(manga.normalizedDomain, manga.entryChapterUrl)
            ?: error("A backup manga could not be merged.")
        require(conflict.matchesBackupIdentity(manga)) {
            "A backup manga ID conflicts with an unrelated saved manga."
        }
        return conflict.id
    }

    private suspend fun pruneCheckAttempts(mangaId: String) {
        val attempts = checkAttemptDao.getForRetention(mangaId).map { it.toDomain() }
        val retainedIds = CheckAttemptRetention.retain(attempts).map(CheckAttempt::id)
        if (retainedIds.isNotEmpty()) {
            checkAttemptDao.deleteExceptForManga(mangaId, retainedIds)
        }
    }

    private fun TrackedChapter.correctDemonicEvolutionMetadata(manga: Manga): TrackedChapter {
        if (!DemonicEvolutionChapterNumber.isSupportedHost(manga.normalizedDomain)) return this
        val number = DemonicEvolutionChapterNumber.fromUrl(url) ?: return this
        return copy(
            label = localizedMessage("Chapter $number", "Capítulo $number"),
            chapterKind = "NUMBERED",
            normalizedNumber = number,
        )
    }

    private fun validateBackupSnapshot(snapshot: MangaBackupSnapshot) {
        require(snapshot.formatVersion == MangaBackupSnapshot.CURRENT_FORMAT_VERSION) {
            "The backup format version is not supported."
        }
        val mangaIds = snapshot.mangas.map { it.manga.id }
        require(mangaIds.all(String::isNotBlank) && mangaIds.distinct().size == mangaIds.size) {
            "The backup contains invalid or duplicate manga IDs."
        }
        val chapterIds = snapshot.mangas.flatMap { entry -> entry.chapters.map { it.id } }
        require(chapterIds.all(String::isNotBlank) && chapterIds.distinct().size == chapterIds.size) {
            "The backup contains invalid or duplicate chapter IDs."
        }
        snapshot.mangas.forEach { entry ->
            require(entry.chapters.all { it.mangaId == entry.manga.id }) {
                "The backup contains a chapter assigned to the wrong manga."
            }
            require(entry.chapters.map { it.sourceChapterKey }.distinct().size == entry.chapters.size) {
                "The backup contains duplicate chapter keys."
            }
            val chapterIdsForManga = entry.chapters.mapTo(mutableSetOf()) { it.id }
            require(entry.readingHistory.all { it.chapterId in chapterIdsForManga }) {
                "The backup contains reading history for an unknown chapter."
            }
            val monitoringSettings = entry.monitoringSettings
            require(monitoringSettings == null || monitoringSettings.mangaId == entry.manga.id) {
                "The backup contains monitoring settings for the wrong manga."
            }
            require(entry.checkAttempts.all { it.mangaId == entry.manga.id }) {
                "The backup contains a check attempt for the wrong manga."
            }
        }
        val configurationHosts = snapshot.siteConfigurations.map { it.normalizedHost }
        require(configurationHosts.distinct().size == configurationHosts.size) {
            "The backup contains duplicate site configurations."
        }
    }
}

private fun MangaBackupEntry.wasFoundInSuccessfulCheck(chapter: TrackedChapter): Boolean =
    chapter.firstDetectedAtEpochMillis > manga.createdAtEpochMillis &&
        checkAttempts.any { attempt ->
            attempt.outcome == "SUCCESS" &&
                (attempt.finishedAtEpochMillis ?: attempt.startedAtEpochMillis) ==
                chapter.firstDetectedAtEpochMillis
        }

private fun MangaEntity.matchesBackupIdentity(manga: Manga): Boolean =
    normalizedDomain == manga.normalizedDomain &&
        if (seriesUrl != null && manga.seriesUrl != null) {
            seriesUrl == manga.seriesUrl
        } else {
            entryChapterUrl == manga.entryChapterUrl
        }

private fun ReadingHistoryEntity.fingerprint() =
    ReadingHistoryFingerprint(chapterId, action, origin, occurredAtEpochMillis)

private fun CheckAttempt.fingerprint() =
    CheckAttemptFingerprint(
        mangaId = mangaId,
        trigger = trigger,
        startedAtEpochMillis = startedAtEpochMillis,
        finishedAtEpochMillis = finishedAtEpochMillis,
        outcome = outcome,
        errorCode = errorCode,
    )

private fun CheckAttemptEntity.fingerprint() =
    CheckAttemptFingerprint(
        mangaId = mangaId,
        trigger = trigger,
        startedAtEpochMillis = startedAtEpochMillis,
        finishedAtEpochMillis = finishedAtEpochMillis,
        outcome = outcome,
        errorCode = errorCode,
    )

private data class ReadingHistoryFingerprint(
    val chapterId: String,
    val action: String,
    val origin: String,
    val occurredAtEpochMillis: Long,
)

private data class CheckAttemptFingerprint(
    val mangaId: String,
    val trigger: String,
    val startedAtEpochMillis: Long,
    val finishedAtEpochMillis: Long?,
    val outcome: String,
    val errorCode: String?,
)
