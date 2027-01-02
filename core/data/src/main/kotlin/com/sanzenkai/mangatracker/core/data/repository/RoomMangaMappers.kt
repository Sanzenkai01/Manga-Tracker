package com.sanzenkai.mangatracker.core.data.repository

import com.sanzenkai.mangatracker.core.data.local.entity.ChapterEntity
import com.sanzenkai.mangatracker.core.data.local.entity.CheckAttemptEntity
import com.sanzenkai.mangatracker.core.data.local.entity.MangaEntity
import com.sanzenkai.mangatracker.core.data.local.entity.MonitoringSettingsEntity
import com.sanzenkai.mangatracker.core.data.local.entity.SiteConfigurationEntity
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.DiscoveredChapter
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.SiteConfiguration
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.normalizeChapterLabel

internal fun Manga.toEntity() =
    MangaEntity(
        id = id,
        title = title,
        originalCoverUrl = originalCoverUrl,
        seriesUrl = seriesUrl,
        entryChapterUrl = entryChapterUrl,
        normalizedDomain = normalizedDomain,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        customCoverUri = customCoverUri,
        status = status.name,
        isFavorite = isFavorite,
        rating = rating,
        isSecret = isSecret,
        secretSiteKey = secretSiteKey,
        isMuted = isMuted,
    )

internal fun MangaEntity.toDomain() =
    Manga(
        id = id,
        title = title,
        originalCoverUrl = originalCoverUrl,
        seriesUrl = seriesUrl,
        entryChapterUrl = entryChapterUrl,
        normalizedDomain = normalizedDomain,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        customCoverUri = customCoverUri,
        status = MangaStatus.valueOf(status),
        isFavorite = isFavorite,
        rating = rating,
        isSecret = isSecret,
        secretSiteKey = secretSiteKey,
        isMuted = isMuted,
    )

internal fun DiscoveredChapter.toEntity(
    id: String,
    mangaId: String,
    firstDetectedAtEpochMillis: Long,
    isForecastEligible: Boolean = false,
) = ChapterEntity(
    id = id,
    mangaId = mangaId,
    sourceChapterKey = sourceChapterKey,
    label = normalizeChapterLabel(label, normalizedNumber),
    chapterKind = chapterKind,
    normalizedNumber = normalizedNumber,
    url = url,
    publishedAtEpochMillis = publishedAtEpochMillis,
    firstDetectedAtEpochMillis = firstDetectedAtEpochMillis,
    notificationPostedAtEpochMillis = null,
    isForecastEligible = isForecastEligible,
    isMuted = false,
    previewImageUrl = previewImageUrl,
)

internal fun ChapterEntity.toDomain(isRead: Boolean) =
    TrackedChapter(
        id = id,
        mangaId = mangaId,
        sourceChapterKey = sourceChapterKey,
        label = normalizeChapterLabel(label, normalizedNumber),
        chapterKind = chapterKind,
        normalizedNumber = normalizedNumber,
        url = url,
        publishedAtEpochMillis = publishedAtEpochMillis,
        firstDetectedAtEpochMillis = firstDetectedAtEpochMillis,
        notificationPostedAtEpochMillis = notificationPostedAtEpochMillis,
        isRead = isRead,
        isForecastEligible = isForecastEligible,
        isMuted = isMuted,
        previewImageUrl = previewImageUrl,
    )

internal fun TrackedChapter.toEntity() =
    ChapterEntity(
        id = id,
        mangaId = mangaId,
        sourceChapterKey = sourceChapterKey,
        label = label,
        chapterKind = chapterKind,
        normalizedNumber = normalizedNumber,
        url = url,
        publishedAtEpochMillis = publishedAtEpochMillis,
        firstDetectedAtEpochMillis = firstDetectedAtEpochMillis,
        notificationPostedAtEpochMillis = notificationPostedAtEpochMillis,
        isForecastEligible = isForecastEligible,
        isMuted = isMuted,
        previewImageUrl = previewImageUrl,
    )

internal fun SiteConfiguration.toEntity() =
    SiteConfigurationEntity(
        normalizedHost = normalizedHost,
        parserId = parserId,
        formatVersion = formatVersion,
        configJson = configJson,
        updatedAtEpochMillis = updatedAtEpochMillis,
        validatedAtEpochMillis = validatedAtEpochMillis,
    )

internal fun SiteConfigurationEntity.toDomain() =
    SiteConfiguration(
        normalizedHost = normalizedHost,
        parserId = parserId,
        formatVersion = formatVersion,
        configJson = configJson,
        updatedAtEpochMillis = updatedAtEpochMillis,
        validatedAtEpochMillis = validatedAtEpochMillis,
    )

internal fun MonitoringSettings.toEntity() =
    MonitoringSettingsEntity(
        mangaId = mangaId,
        isEnabled = isEnabled,
        lastAttemptAtEpochMillis = lastAttemptAtEpochMillis,
        lastSuccessAtEpochMillis = lastSuccessAtEpochMillis,
        lastOutcome = lastOutcome,
    )

internal fun MonitoringSettingsEntity.toDomain() =
    MonitoringSettings(
        mangaId = mangaId,
        isEnabled = isEnabled,
        lastAttemptAtEpochMillis = lastAttemptAtEpochMillis,
        lastSuccessAtEpochMillis = lastSuccessAtEpochMillis,
        lastOutcome = lastOutcome,
    )

internal fun CheckAttempt.toEntity() =
    CheckAttemptEntity(
        id = id,
        mangaId = mangaId,
        trigger = trigger,
        startedAtEpochMillis = startedAtEpochMillis,
        finishedAtEpochMillis = finishedAtEpochMillis,
        outcome = outcome,
        errorCode = errorCode,
    )

internal fun CheckAttemptEntity.toDomain() =
    CheckAttempt(
        id = id,
        mangaId = mangaId,
        trigger = trigger,
        startedAtEpochMillis = startedAtEpochMillis,
        finishedAtEpochMillis = finishedAtEpochMillis,
        outcome = outcome,
        errorCode = errorCode,
    )

