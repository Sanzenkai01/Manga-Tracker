package com.sanzenkai.mangatracker.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.sanzenkai.mangatracker.core.data.local.entity.ChapterEntity
import com.sanzenkai.mangatracker.core.data.local.entity.ChapterWithReadingState
import com.sanzenkai.mangatracker.core.data.local.entity.RecentlyFoundChapterRow
import kotlinx.coroutines.flow.Flow

@Dao
interface ChapterDao {
    @Query(
        """
        SELECT chapter.*, COALESCE(reading_state.isRead, 0) AS isRead
        FROM chapter
        INNER JOIN manga ON manga.id = chapter.mangaId
        LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
        WHERE manga.isSecret = 0
        ORDER BY chapter.mangaId,
                 chapter.firstDetectedAtEpochMillis DESC,
                 chapter.id ASC
        """,
    )
    suspend fun getAllForBackup(): List<ChapterWithReadingState>

    @Query(
        """
        SELECT chapter.*, COALESCE(reading_state.isRead, 0) AS isRead
        FROM chapter
        INNER JOIN manga ON manga.id = chapter.mangaId
        LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
        WHERE manga.isSecret = 1
        ORDER BY chapter.mangaId,
                 chapter.firstDetectedAtEpochMillis DESC,
                 chapter.id ASC
        """,
    )
    suspend fun getAllForSecretBackup(): List<ChapterWithReadingState>

    @Query(
        """
        SELECT chapter.*, COALESCE(reading_state.isRead, 0) AS isRead
        FROM chapter
        INNER JOIN manga ON manga.id = chapter.mangaId
        LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
        WHERE chapter.mangaId = :mangaId AND manga.isSecret = :isSecret
        ORDER BY CASE WHEN chapter.chapterKind = 'NUMBERED' THEN 0 ELSE 1 END ASC,
                 CASE WHEN chapter.chapterKind = 'NUMBERED'
                      THEN CAST(chapter.normalizedNumber AS REAL) END DESC,
                 chapter.firstDetectedAtEpochMillis DESC,
                 chapter.id ASC
        """,
    )
    fun observeForManga(mangaId: String, isSecret: Boolean): Flow<List<ChapterWithReadingState>>

    @Query(
        """
        SELECT chapter.id AS chapterId,
               chapter.mangaId AS mangaId,
               manga.title AS mangaTitle,
               chapter.label AS chapterLabel,
               chapter.url AS chapterUrl,
               chapter.chapterKind AS chapterKind,
               chapter.normalizedNumber AS normalizedNumber,
               chapter.firstDetectedAtEpochMillis AS firstDetectedAtEpochMillis,
               COALESCE(reading_state.isRead, 0) AS isRead
        FROM chapter
        INNER JOIN manga ON manga.id = chapter.mangaId
        LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
        WHERE manga.isSecret = 0
          AND chapter.firstDetectedAtEpochMillis >= :sinceEpochMillis
          AND chapter.firstDetectedAtEpochMillis > manga.createdAtEpochMillis
          AND EXISTS (
              SELECT 1
              FROM check_attempt
              WHERE check_attempt.mangaId = manga.id
                AND check_attempt.outcome = 'SUCCESS'
                AND COALESCE(
                    check_attempt.finishedAtEpochMillis,
                    check_attempt.startedAtEpochMillis
                ) = chapter.firstDetectedAtEpochMillis
          )
        ORDER BY chapter.firstDetectedAtEpochMillis DESC,
                 manga.title COLLATE NOCASE ASC,
                 chapter.id ASC
        """,
    )
    fun observeRecentlyFoundChapters(
        sinceEpochMillis: Long,
    ): Flow<List<RecentlyFoundChapterRow>>

    @Query(
        """
        SELECT COUNT(*)
        FROM chapter
        LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
        WHERE chapter.mangaId = :mangaId
          AND COALESCE(reading_state.isRead, 0) = 0
          AND EXISTS (SELECT 1 FROM manga WHERE manga.id = chapter.mangaId AND manga.isSecret = 0)
        """,
    )
    fun observeUnreadCount(mangaId: String): Flow<Int>

    @Query("SELECT * FROM chapter WHERE id = :chapterId")
    suspend fun getById(chapterId: String): ChapterEntity?

    @Query(
        """
        SELECT chapter.* FROM chapter
        INNER JOIN manga ON manga.id = chapter.mangaId
        WHERE chapter.id = :chapterId AND manga.isSecret = 0
        """,
    )
    suspend fun getNormalById(chapterId: String): ChapterEntity?

    @Query("SELECT * FROM chapter WHERE mangaId = :mangaId")
    suspend fun getAllForManga(mangaId: String): List<ChapterEntity>

    @Query(
        """
        SELECT chapter.*, COALESCE(reading_state.isRead, 0) AS isRead
        FROM chapter
        INNER JOIN pending_chapter_notification
            ON pending_chapter_notification.chapterId = chapter.id
        INNER JOIN manga ON manga.id = chapter.mangaId
        LEFT JOIN reading_state ON reading_state.chapterId = chapter.id
        WHERE chapter.mangaId = :mangaId
            AND manga.isSecret = 0
            AND chapter.notificationPostedAtEpochMillis IS NULL
            AND COALESCE(reading_state.isRead, 0) = 0
        ORDER BY chapter.firstDetectedAtEpochMillis ASC, chapter.id ASC
        """,
    )
    suspend fun getPendingNotificationChapters(mangaId: String): List<ChapterWithReadingState>

    @Query(
        """
        SELECT chapter.id FROM chapter
        INNER JOIN manga ON manga.id = chapter.mangaId
        WHERE chapter.mangaId IN (:mangaIds) AND manga.isSecret = 0
        """,
    )
    suspend fun getIdsForMangaIds(mangaIds: List<String>): List<String>

    @Query("SELECT id FROM chapter WHERE mangaId IN (:mangaIds)")
    suspend fun getIdsForAllMangaIds(mangaIds: List<String>): List<String>

    @Query(
        """
        UPDATE chapter SET isMuted = :isMuted
        WHERE id = :chapterId AND mangaId = :mangaId
          AND EXISTS (SELECT 1 FROM manga WHERE manga.id = :mangaId AND manga.isSecret = 1)
        """,
    )
    suspend fun setMuted(mangaId: String, chapterId: String, isMuted: Boolean): Int

    @Query("DELETE FROM chapter WHERE mangaId IN (:mangaIds)")
    suspend fun deleteForMangaIds(mangaIds: List<String>): Int

    @Query(
        """
        UPDATE chapter
        SET notificationPostedAtEpochMillis = :postedAtEpochMillis
        WHERE id = :chapterId AND notificationPostedAtEpochMillis IS NULL
        """,
    )
    suspend fun markNotificationPosted(chapterId: String, postedAtEpochMillis: Long): Int

    @Query(
        """
        SELECT * FROM chapter
        WHERE mangaId = :mangaId AND sourceChapterKey = :sourceChapterKey
        LIMIT 1
        """,
    )
    suspend fun getBySourceKey(mangaId: String, sourceChapterKey: String): ChapterEntity?

    @Query(
        """
        SELECT * FROM chapter
        WHERE mangaId = :mangaId AND url = :url
        LIMIT 1
        """,
    )
    suspend fun getByMangaAndUrl(mangaId: String, url: String): ChapterEntity?

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(chapter: ChapterEntity): Long

    @Query(
        """
        UPDATE chapter
        SET label = :label,
            chapterKind = :chapterKind,
            normalizedNumber = :normalizedNumber,
            url = :url,
            publishedAtEpochMillis = COALESCE(:publishedAtEpochMillis, publishedAtEpochMillis),
            previewImageUrl = COALESCE(:previewImageUrl, previewImageUrl)
        WHERE id = :chapterId
        """,
    )
    suspend fun updateMetadata(
        chapterId: String,
        label: String,
        chapterKind: String,
        normalizedNumber: String?,
        url: String,
        publishedAtEpochMillis: Long?,
        previewImageUrl: String?,
    )

    @Query("UPDATE chapter SET isForecastEligible = 1 WHERE id = :chapterId")
    suspend fun markForecastEligible(chapterId: String)

    @Query(
        """
        UPDATE chapter
        SET sourceChapterKey = :sourceChapterKey,
            label = :label,
            chapterKind = :chapterKind,
            normalizedNumber = :normalizedNumber,
            url = :url,
            publishedAtEpochMillis = COALESCE(:publishedAtEpochMillis, publishedAtEpochMillis),
            previewImageUrl = COALESCE(:previewImageUrl, previewImageUrl)
        WHERE id = :chapterId
        """,
    )
    suspend fun updateSourceMetadata(
        chapterId: String,
        sourceChapterKey: String,
        label: String,
        chapterKind: String,
        normalizedNumber: String?,
        url: String,
        publishedAtEpochMillis: Long?,
        previewImageUrl: String?,
    )

    @Query("UPDATE chapter SET sourceChapterKey = :sourceChapterKey WHERE id = :chapterId")
    suspend fun updateSourceChapterKey(chapterId: String, sourceChapterKey: String)
}
