package com.sanzenkai.mangatracker.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.sanzenkai.mangatracker.core.data.local.entity.MangaEntity
import com.sanzenkai.mangatracker.core.data.local.entity.MangaLibraryRow
import kotlinx.coroutines.flow.Flow

@Dao
interface MangaDao {
    @Query(
        """
        SELECT
            manga.id AS id,
            manga.title AS title,
            manga.originalCoverUrl AS originalCoverUrl,
            COALESCE(manga.seriesUrl, manga.entryChapterUrl) AS siteConfigurationUrl,
            manga.normalizedDomain AS normalizedDomain,
            manga.customCoverUri AS customCoverUri,
            manga.status AS status,
            manga.isFavorite AS isFavorite,
            manga.rating AS rating,
            manga.isSecret AS isSecret,
            manga.secretSiteKey AS secretSiteKey,
            manga.isMuted AS isMuted,
            (
                SELECT chapter.label
                FROM chapter
                WHERE chapter.mangaId = manga.id
                ORDER BY CASE WHEN chapter.chapterKind = 'NUMBERED' THEN 0 ELSE 1 END ASC,
                         CASE WHEN chapter.chapterKind = 'NUMBERED'
                              THEN CAST(chapter.normalizedNumber AS REAL) END DESC,
                         COALESCE(chapter.publishedAtEpochMillis, chapter.firstDetectedAtEpochMillis) DESC,
                         chapter.firstDetectedAtEpochMillis DESC,
                         chapter.id ASC
                LIMIT 1
            ) AS latestChapterLabel,
            (
                SELECT chapter.normalizedNumber
                FROM chapter
                WHERE chapter.mangaId = manga.id AND chapter.chapterKind = 'NUMBERED'
                ORDER BY CAST(chapter.normalizedNumber AS REAL) DESC,
                         COALESCE(chapter.publishedAtEpochMillis, chapter.firstDetectedAtEpochMillis) DESC,
                         chapter.firstDetectedAtEpochMillis DESC,
                         chapter.id ASC
                LIMIT 1
            ) AS latestChapterNumber,
            (
                SELECT COALESCE(chapter.publishedAtEpochMillis, chapter.firstDetectedAtEpochMillis)
                FROM chapter
                WHERE chapter.mangaId = manga.id
                ORDER BY CASE WHEN chapter.chapterKind = 'NUMBERED' THEN 0 ELSE 1 END ASC,
                         CASE WHEN chapter.chapterKind = 'NUMBERED'
                              THEN CAST(chapter.normalizedNumber AS REAL) END DESC,
                         COALESCE(chapter.publishedAtEpochMillis, chapter.firstDetectedAtEpochMillis) DESC,
                         chapter.firstDetectedAtEpochMillis DESC,
                         chapter.id ASC
                LIMIT 1
            ) AS latestChapterAtEpochMillis,
            (
                SELECT COUNT(*)
                FROM chapter
                LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
                WHERE chapter.mangaId = manga.id AND COALESCE(reading_state.isRead, 0) = 0
            ) AS unreadChapterCount,
            (
                SELECT COUNT(*)
                FROM chapter
                LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
                WHERE chapter.mangaId = manga.id
                  AND COALESCE(reading_state.isRead, 0) = 0
                  AND chapter.firstDetectedAtEpochMillis = monitoring_settings.lastSuccessAtEpochMillis
            ) AS newUnreadChapterCount,
            COALESCE(monitoring_settings.isEnabled, 0) AS monitoringEnabled,
            monitoring_settings.lastAttemptAtEpochMillis AS lastAttemptAtEpochMillis,
            monitoring_settings.lastSuccessAtEpochMillis AS lastSuccessAtEpochMillis,
            monitoring_settings.lastOutcome AS lastOutcome
        FROM manga
        LEFT JOIN monitoring_settings ON monitoring_settings.mangaId = manga.id
        WHERE manga.isSecret = :isSecret
        ORDER BY manga.title COLLATE NOCASE ASC
        """,
    )
    fun observeLibraryRows(isSecret: Boolean): Flow<List<MangaLibraryRow>>

    @Query("SELECT * FROM manga WHERE isSecret = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<MangaEntity>>

    @Query("SELECT * FROM manga WHERE isSecret = 0 ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllForBackup(): List<MangaEntity>

    @Query("SELECT * FROM manga WHERE isSecret = 1 ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllForSecretBackup(): List<MangaEntity>

    @Query("SELECT * FROM manga WHERE id = :mangaId AND isSecret = 0")
    suspend fun getById(mangaId: String): MangaEntity?

    @Query("SELECT * FROM manga WHERE id = :mangaId AND isSecret = 1")
    suspend fun getSecretById(mangaId: String): MangaEntity?

    @Query("SELECT * FROM manga WHERE id = :mangaId")
    suspend fun getAnyById(mangaId: String): MangaEntity?

    @Query("SELECT id FROM manga WHERE status IN (:statuses) AND isSecret = 0 ORDER BY id ASC")
    suspend fun getIdsByStatuses(statuses: List<String>): List<String>

    @Query("SELECT * FROM manga WHERE id = :mangaId AND isSecret = 0")
    fun observeById(mangaId: String): Flow<MangaEntity?>

    @Query("SELECT * FROM manga WHERE id = :mangaId AND isSecret = 1")
    fun observeSecretById(mangaId: String): Flow<MangaEntity?>

    @Query("SELECT * FROM manga WHERE secretSiteKey = :key AND isSecret = 1")
    suspend fun getSecretSiteByKey(key: String): MangaEntity?

    @Query("SELECT * FROM manga WHERE secretSiteKey IS NOT NULL AND isSecret = 1 ORDER BY title")
    fun observeSecretSites(): Flow<List<MangaEntity>>

    @Query(
        """
        UPDATE manga
        SET isSecret = :isSecret, updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :mangaId AND secretSiteKey IS NULL
        """,
    )
    suspend fun setSecret(
        mangaId: String,
        isSecret: Boolean,
        updatedAtEpochMillis: Long,
    ): Int

    @Query("UPDATE manga SET isMuted = :isMuted WHERE id = :mangaId AND isSecret = 1")
    suspend fun setSecretMuted(mangaId: String, isMuted: Boolean): Int

    @Query(
        """
        SELECT entryChapterUrl FROM manga
        UNION SELECT seriesUrl FROM manga WHERE seriesUrl IS NOT NULL
        UNION SELECT url FROM chapter
        """,
    )
    suspend fun getAllTrackedUrls(): List<String>

    @Query(
        """
        SELECT * FROM manga
        WHERE normalizedDomain = :normalizedDomain AND seriesUrl = :seriesUrl
        LIMIT 1
        """,
    )
    suspend fun findBySeries(normalizedDomain: String, seriesUrl: String): MangaEntity?

    @Query(
        """
        SELECT * FROM manga
        WHERE normalizedDomain = :normalizedDomain AND seriesUrl = :seriesUrl AND isSecret = 0
        LIMIT 1
        """,
    )
    suspend fun findNormalBySeries(normalizedDomain: String, seriesUrl: String): MangaEntity?

    @Query(
        """
        SELECT * FROM manga
        WHERE normalizedDomain = :normalizedDomain AND seriesUrl = :seriesUrl AND isSecret = 1
        LIMIT 1
        """,
    )
    suspend fun findSecretBySeries(normalizedDomain: String, seriesUrl: String): MangaEntity?

    @Query(
        """
        SELECT * FROM manga
        WHERE normalizedDomain = :normalizedDomain AND entryChapterUrl = :entryChapterUrl
        LIMIT 1
        """,
    )
    suspend fun findByEntryChapter(normalizedDomain: String, entryChapterUrl: String): MangaEntity?

    @Query(
        """
        SELECT * FROM manga
        WHERE normalizedDomain = :normalizedDomain AND entryChapterUrl = :entryChapterUrl
          AND isSecret = 0
        LIMIT 1
        """,
    )
    suspend fun findNormalByEntryChapter(
        normalizedDomain: String,
        entryChapterUrl: String,
    ): MangaEntity?

    @Query(
        """
        SELECT * FROM manga
        WHERE normalizedDomain = :normalizedDomain AND entryChapterUrl = :entryChapterUrl
          AND isSecret = 1
        LIMIT 1
        """,
    )
    suspend fun findSecretByEntryChapter(
        normalizedDomain: String,
        entryChapterUrl: String,
    ): MangaEntity?

    @Query(
        """
        UPDATE manga
        SET normalizedDomain = :normalizedDomain,
            seriesUrl = :seriesUrl,
            entryChapterUrl = :entryChapterUrl,
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :mangaId AND isSecret = 0
        """,
    )
    suspend fun updateSource(
        mangaId: String,
        normalizedDomain: String,
        seriesUrl: String,
        entryChapterUrl: String,
        updatedAtEpochMillis: Long,
    ): Int

    @Query(
        """
        UPDATE manga
        SET status = :status,
            isFavorite = :isFavorite,
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :mangaId AND isSecret = 0
        """,
    )
    suspend fun updateTrackingState(
        mangaId: String,
        status: String,
        isFavorite: Boolean,
        updatedAtEpochMillis: Long,
    ): Int

    @Query(
        """
        UPDATE manga
        SET status = COALESCE(:status, status),
            isFavorite = COALESCE(:isFavorite, isFavorite),
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id IN (:mangaIds) AND isSecret = 0
        """,
    )
    suspend fun updateTrackingStates(
        mangaIds: List<String>,
        status: String?,
        isFavorite: Boolean?,
        updatedAtEpochMillis: Long,
    ): Int

    @Query(
        """
        UPDATE manga
        SET rating = :rating, updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :mangaId AND isSecret = 0
        """,
    )
    suspend fun setRating(
        mangaId: String,
        rating: Int?,
        updatedAtEpochMillis: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(manga: MangaEntity): Long

    @Upsert
    suspend fun upsert(manga: MangaEntity)

    @Query(
        """
        UPDATE manga
        SET customCoverUri = :uri, updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :mangaId AND isSecret = 0
        """,
    )
    suspend fun setCustomCoverUri(
        mangaId: String,
        uri: String?,
        updatedAtEpochMillis: Long,
    ): Int

    @Query(
        """
        UPDATE manga
        SET originalCoverUrl = :coverUrl, updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :mangaId AND isSecret = 1 AND secretSiteKey IS NOT NULL
        """,
    )
    suspend fun setSecretSiteCoverUrl(
        mangaId: String,
        coverUrl: String,
        updatedAtEpochMillis: Long,
    ): Int

    @Query(
        """
        UPDATE manga
        SET title = COALESCE(NULLIF(TRIM(title), ''), NULLIF(TRIM(:title), ''), title),
            originalCoverUrl = COALESCE(
                NULLIF(TRIM(originalCoverUrl), ''),
                NULLIF(TRIM(:originalCoverUrl), '')
            ),
            seriesUrl = COALESCE(
                NULLIF(TRIM(seriesUrl), ''),
                NULLIF(TRIM(:seriesUrl), '')
            ),
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :mangaId AND isSecret = 0
          AND (
              (NULLIF(TRIM(title), '') IS NULL AND NULLIF(TRIM(:title), '') IS NOT NULL)
              OR (
                  NULLIF(TRIM(originalCoverUrl), '') IS NULL
                  AND NULLIF(TRIM(:originalCoverUrl), '') IS NOT NULL
              )
              OR (
                  NULLIF(TRIM(seriesUrl), '') IS NULL
                  AND NULLIF(TRIM(:seriesUrl), '') IS NOT NULL
              )
          )
        """,
    )
    suspend fun fillMissingMetadata(
        mangaId: String,
        title: String?,
        originalCoverUrl: String?,
        seriesUrl: String?,
        updatedAtEpochMillis: Long,
    ): Int

    @Query("DELETE FROM manga WHERE id IN (:mangaIds) AND isSecret = 0")
    suspend fun deleteByIds(mangaIds: List<String>): Int

    @Query("DELETE FROM manga WHERE id IN (:mangaIds) AND isSecret = 1")
    suspend fun deleteSecretByIds(mangaIds: List<String>): Int

    @Query("SELECT id FROM manga WHERE isSecret = 1")
    suspend fun getSecretIds(): List<String>

    @Query(
        """
        SELECT id FROM manga
        WHERE isSecret = 1 AND secretSiteKey IS NOT NULL
        ORDER BY secretSiteKey
        """,
    )
    suspend fun getSecretSiteIds(): List<String>
}
