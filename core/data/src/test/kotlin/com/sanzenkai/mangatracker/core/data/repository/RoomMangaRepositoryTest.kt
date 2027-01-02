package com.sanzenkai.mangatracker.core.data.repository

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_1_2
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_2_3
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_3_4
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_4_5
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_5_6
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_6_7
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_7_8
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_8_9
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_9_10
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_10_11
import com.sanzenkai.mangatracker.core.data.local.MIGRATION_11_12
import com.sanzenkai.mangatracker.core.data.local.seedSecretSources
import com.sanzenkai.mangatracker.core.data.local.MangaTrackerDatabase
import com.sanzenkai.mangatracker.core.data.local.entity.ChapterEntity
import com.sanzenkai.mangatracker.core.data.local.entity.MonitoringSettingsEntity
import com.sanzenkai.mangatracker.core.data.local.entity.ReadingStateEntity
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.DiscoveredChapter
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupEntry
import com.sanzenkai.mangatracker.core.domain.model.MangaMetadataUpdate
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupSnapshot
import com.sanzenkai.mangatracker.core.domain.model.MangaRegistrationResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceReplacementResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceUpdate
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.ReadingAction
import com.sanzenkai.mangatracker.core.domain.model.ReadingActionOrigin
import com.sanzenkai.mangatracker.core.domain.model.ReadingHistoryEntry
import com.sanzenkai.mangatracker.core.domain.model.SiteConfiguration
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class RoomMangaRepositoryTest {
    private lateinit var context: Context
    private lateinit var databaseDirectory: File
    private lateinit var databaseName: String
    private lateinit var database: MangaTrackerDatabase
    private lateinit var repository: RoomMangaRepository
    private var nextId = 0

    @Before
    fun setUp() {
        databaseName = "manga-tracker.db"
        databaseDirectory = File(
            System.getProperty("java.io.tmpdir"),
            "manga-tracker-test-${UUID.randomUUID()}",
        )
        check(databaseDirectory.mkdirs())
        context = FileDatabaseContext(RuntimeEnvironment.getApplication(), databaseDirectory)
        database = openDatabase()
        repository = newRepository()
    }

    @After
    fun tearDown() {
        database.close()
        databaseDirectory.deleteRecursively()
    }

    @Test
    fun observingChapterDoesNotChangeReadStateButExplicitActionsDo() = runBlocking {
        repository.saveManga(testManga)
        val chapterId = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        ).newChapterIds.single()

        assertFalse(repository.observeChapters(testManga.id).first().single().isRead)
        assertTrue(repository.observeReadingHistory(chapterId).first().isEmpty())
        assertFalse(repository.observeChapters(testManga.id).first().single().isRead)
        assertFalse(
            repository.setChapterReadState(
                chapterId = chapterId,
                action = ReadingAction.UNREAD,
                origin = ReadingActionOrigin.DETAIL_SCREEN,
                occurredAtEpochMillis = 15L,
            ),
        )
        assertTrue(repository.observeReadingHistory(chapterId).first().isEmpty())

        assertTrue(
            repository.setChapterReadState(
                chapterId = chapterId,
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.DETAIL_SCREEN,
                occurredAtEpochMillis = 20L,
            ),
        )
        assertFalse(
            repository.setChapterReadState(
                chapterId = chapterId,
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.DETAIL_SCREEN,
                occurredAtEpochMillis = 21L,
            ),
        )
        assertTrue(
            repository.setChapterReadState(
                chapterId = chapterId,
                action = ReadingAction.UNREAD,
                origin = ReadingActionOrigin.NOTIFICATION_ACTION,
                occurredAtEpochMillis = 30L,
            ),
        )

        assertFalse(repository.observeChapters(testManga.id).first().single().isRead)
        assertEquals(
            listOf(ReadingAction.UNREAD, ReadingAction.READ),
            repository.observeReadingHistory(chapterId).first().map { it.action },
        )
    }

    @Test
    fun backupSnapshotKeepsReadingAndMonitoringDataTogether() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        )
        val chapterId = repository.observeChapters(testManga.id).first().single().id
        repository.setChapterReadState(
            chapterId = chapterId,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )
        repository.saveSiteConfiguration(
            SiteConfiguration(
                normalizedHost = "example.test",
                parserId = "manual-css",
                formatVersion = 2,
                configJson = """{"chapter":"a.chapter"}""",
                updatedAtEpochMillis = 25L,
                validatedAtEpochMillis = 24L,
            ),
        )
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = testManga.id,
                isEnabled = true,
                lastAttemptAtEpochMillis = 30L,
                lastSuccessAtEpochMillis = 29L,
                lastOutcome = "SUCCESS",
            ),
        )
        repository.recordCheckAttempt(
            CheckAttempt(
                id = "backup-attempt",
                mangaId = testManga.id,
                trigger = "MANUAL",
                startedAtEpochMillis = 30L,
                finishedAtEpochMillis = 31L,
                outcome = "SUCCESS",
                errorCode = null,
            ),
        )

        val backup = repository.createBackupSnapshot(exportedAtEpochMillis = 40L)
        val backedUpManga = backup.mangas.single()

        assertEquals(40L, backup.exportedAtEpochMillis)
        assertEquals(testManga, backedUpManga.manga)
        assertTrue(backedUpManga.chapters.single().isRead)
        assertEquals(ReadingAction.READ, backedUpManga.readingHistory.single().action)
        assertTrue(backedUpManga.monitoringSettings?.isEnabled == true)
        assertEquals("backup-attempt", backedUpManga.checkAttempts.single().id)
        assertEquals("manual-css", backup.siteConfigurations.single().parserId)
    }

    @Test
    fun secretMangaIsHiddenFromEveryNormalLibrarySurfaceAndDefaultBackup() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("secret-chapter")),
            detectedAtEpochMillis = 10L,
        )
        val chapterId = repository.observeChapters(testManga.id).first().single().id
        repository.setChapterReadState(
            chapterId = chapterId,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )

        assertTrue(repository.setMangaSecret(testManga.id, true))
        assertTrue(repository.observeLibrary().first().isEmpty())
        assertNull(repository.observeManga(testManga.id).first())
        assertTrue(repository.observeChapters(testManga.id).first().isEmpty())
        assertTrue(repository.observeReadingHistory(chapterId).first().isEmpty())
        assertTrue(repository.observeRecentlyFoundChapters(0L).first().isEmpty())
        assertTrue(repository.getPendingChapterNotifications(testManga.id).isEmpty())
        assertTrue(repository.createBackupSnapshot(30L).mangas.isEmpty())
        assertTrue(
            repository.observeSecretLibrary().first()
                .single { it.id == testManga.id }
                .isSecret,
        )
        assertEquals(1, repository.observeSecretChapters(testManga.id).first().size)
        assertTrue(repository.observeSecretManga(testManga.id).first()?.isSecret == true)
    }

    @Test
    fun registeringAsPrivateMovesExistingMangaAndDisablesItsMonitoring() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("existing-chapter")),
            detectedAtEpochMillis = 10L,
            monitoringEnabled = true,
        )
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = testManga.id,
                isEnabled = true,
                lastAttemptAtEpochMillis = 12L,
                lastSuccessAtEpochMillis = 11L,
                lastOutcome = "SUCCESS",
            ),
        )
        val existingChapter = repository.observeChapters(testManga.id).first().single()
        repository.setChapterReadState(
            chapterId = existingChapter.id,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 13L,
        )

        val result = repository.registerManga(
            manga = testManga.copy(isSecret = true),
            initialChapters = listOf(testChapter("existing-chapter"), testChapter("new-chapter")),
            detectedAtEpochMillis = 20L,
            monitoringEnabled = true,
        )

        assertEquals(MangaRegistrationResult.AlreadyTracked(testManga.id), result)
        assertTrue(repository.observeLibrary().first().isEmpty())
        assertTrue(repository.observeSecretManga(testManga.id).first()?.isSecret == true)
        val secretChapters = repository.observeSecretChapters(testManga.id).first()
        assertEquals(2, secretChapters.size)
        assertTrue(secretChapters.single { it.isRead }.isRead)
        assertFalse(repository.observeSecretMonitoringSettings(testManga.id).first()?.isEnabled == true)
    }

    @Test
    fun registeringNewPrivateMangaStoresItsChaptersOnlyInThePrivateLibrary() = runBlocking {
        val privateManga = testManga.copy(id = "new-private-manga", isSecret = true)

        val result = repository.registerManga(
            manga = privateManga,
            initialChapters = listOf(testChapter("private-first-chapter")),
            detectedAtEpochMillis = 10L,
            monitoringEnabled = true,
        )

        assertEquals(MangaRegistrationResult.Added(privateManga.id, 1), result)
        assertTrue(repository.observeLibrary().first().isEmpty())
        assertTrue(repository.observeManga(privateManga.id).first() == null)
        assertEquals(1, repository.observeSecretChapters(privateManga.id).first().size)
        assertFalse(
            repository.observeSecretMonitoringSettings(privateManga.id).first()?.isEnabled == true,
        )
    }

    @Test
    fun privateBackupIncludesSecretDataWhileNormalRestoreRejectsIt() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("secret-backup-chapter")),
            detectedAtEpochMillis = 10L,
        )
        val chapter = repository.observeChapters(testManga.id).first().single()
        assertTrue(repository.setMangaSecret(testManga.id, true))
        assertTrue(repository.setSecretChapterMuted(testManga.id, chapter.id, true))
        assertTrue(repository.setSecretMangaMuted(testManga.id, true))

        val privateSnapshot = repository.createSecretBackupSnapshot(20L)

        assertTrue(repository.createBackupSnapshot(21L).mangas.none { it.manga.id == testManga.id })
        val backedUpManga = privateSnapshot.mangas.single { it.manga.id == testManga.id }
        assertTrue(backedUpManga.manga.isSecret)
        assertTrue(backedUpManga.manga.isMuted)
        assertTrue(backedUpManga.chapters.single().isMuted)
        try {
            repository.restoreBackup(privateSnapshot)
            throw AssertionError("The ordinary restore accepted private data.")
        } catch (_: IllegalArgumentException) {
            // Expected: private snapshots must only be restored through the encrypted flow.
        }
    }

    @Test
    fun secretSiteSnapshotUsesStableChapterKeysWithoutQueueingNotifications() = runBlocking {
        val site = repository.observeSecretSites().first()
            .single { it.secretSiteKey == "bakai" }
        val discovered = DiscoveredChapter(
            sourceChapterKey = "https://bakai.org/hentai/release-1/",
            label = "Release 1",
            chapterKind = "SPECIAL",
            normalizedNumber = null,
            url = "https://bakai.org/hentai/release-1/",
            publishedAtEpochMillis = null,
            previewImageUrl = "https://img.bakai.org/release-1.jpg",
        )
        val snapshot = ValidatedChapterSnapshot.fromParserSuccess(
            chapters = listOf(discovered),
            isComplete = true,
        )
        val attempt = checkAttempt(
            id = "secret-site-check",
            startedAt = 10L,
            finishedAt = 11L,
            outcome = "SUCCESS",
            errorCode = null,
            mangaId = site.id,
        )

        val coverUrl = "https://img.bakai.org/private-cover.jpg"
        assertEquals(
            1,
            repository.recordSecretSiteCheck(
                site.id,
                snapshot,
                attempt,
                latestCoverUrl = coverUrl,
            ).newChapterIds.size,
        )
        assertEquals(
            coverUrl,
            repository.observeSecretSites().first().single { it.id == site.id }.originalCoverUrl,
        )
        val chapterId = repository.observeSecretChapters(site.id).first().single().id
        assertEquals(
            "https://img.bakai.org/release-1.jpg",
            repository.observeSecretChapters(site.id).first().single().previewImageUrl,
        )
        database.readingStateDao().upsert(
            ReadingStateEntity(
                chapterId = chapterId,
                isRead = true,
                changedAtEpochMillis = 12L,
            ),
        )
        repository.setSecretChapterMuted(site.id, chapterId, true)
        val refreshedSnapshot = ValidatedChapterSnapshot.fromParserSuccess(
            chapters = listOf(
                discovered.copy(
                    previewImageUrl = "https://img.bakai.org/release-1-updated.jpg",
                ),
            ),
            isComplete = true,
        )
        assertEquals(
            0,
            repository.recordSecretSiteCheck(
                site.id,
                refreshedSnapshot,
                attempt.copy(id = "repeat"),
                latestCoverUrl = coverUrl,
            ).newChapterIds.size,
        )
        assertEquals(
            coverUrl,
            repository.observeSecretSites().first().single { it.id == site.id }.originalCoverUrl,
        )
        assertTrue(repository.getPendingChapterNotifications(site.id).isEmpty())
        val refreshedChapter = repository.observeSecretChapters(site.id).first().single()
        assertEquals("https://img.bakai.org/release-1-updated.jpg", refreshedChapter.previewImageUrl)
        assertTrue(refreshedChapter.isRead)
        assertTrue(refreshedChapter.isMuted)
        assertTrue(repository.observeLibrary().first().isEmpty())
    }

    @Test
    fun migrationFromVersionElevenAddsNullablePreviewWithoutChangingSavedReadState() {
        val migrationDatabaseName = "migration-11.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(migrationDatabaseName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(11) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE `chapter` (
                                    `id` TEXT NOT NULL,
                                    `mangaId` TEXT NOT NULL,
                                    `sourceChapterKey` TEXT NOT NULL,
                                    `label` TEXT NOT NULL,
                                    `chapterKind` TEXT NOT NULL,
                                    `normalizedNumber` TEXT,
                                    `url` TEXT NOT NULL,
                                    `publishedAtEpochMillis` INTEGER,
                                    `firstDetectedAtEpochMillis` INTEGER NOT NULL,
                                    `notificationPostedAtEpochMillis` INTEGER,
                                    `isForecastEligible` INTEGER NOT NULL DEFAULT 0,
                                    `isMuted` INTEGER NOT NULL DEFAULT 0,
                                    PRIMARY KEY(`id`)
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                CREATE TABLE `reading_state` (
                                    `chapterId` TEXT NOT NULL PRIMARY KEY,
                                    `isRead` INTEGER NOT NULL,
                                    `changedAtEpochMillis` INTEGER NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                INSERT INTO `chapter`
                                (`id`, `mangaId`, `sourceChapterKey`, `label`, `chapterKind`,
                                 `normalizedNumber`, `url`, `publishedAtEpochMillis`,
                                 `firstDetectedAtEpochMillis`, `notificationPostedAtEpochMillis`,
                                 `isForecastEligible`, `isMuted`)
                                VALUES ('chapter-1', 'manga-1', 'chapter-1', 'Chapter 1',
                                        'NUMBERED', '1', 'https://example.org/chapter/1',
                                        NULL, 10, NULL, 1, 1)
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                INSERT INTO `reading_state`
                                (`chapterId`, `isRead`, `changedAtEpochMillis`)
                                VALUES ('chapter-1', 1, 20)
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        try {
            val db = helper.writableDatabase
            MIGRATION_11_12.migrate(db)

            db.query(
                "SELECT `id`, `label`, `isForecastEligible`, `isMuted`, `previewImageUrl` " +
                    "FROM `chapter` WHERE `id` = 'chapter-1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("chapter-1", cursor.getString(0))
                assertEquals("Chapter 1", cursor.getString(1))
                assertEquals(1, cursor.getInt(2))
                assertEquals(1, cursor.getInt(3))
                assertTrue(cursor.isNull(4))
            }
            db.query(
                "SELECT `isRead`, `changedAtEpochMillis` FROM `reading_state` " +
                    "WHERE `chapterId` = 'chapter-1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
                assertEquals(20L, cursor.getLong(1))
            }
        } finally {
            helper.close()
            context.deleteDatabase(migrationDatabaseName)
        }
    }

    @Test
    fun privateLibrarySummariesExposeDomainAndLatestNumberedChapter() = runBlocking {
        val privateManga = testManga.copy(isSecret = true)
        repository.saveManga(privateManga)
        database.chapterDao().insertIfMissing(
            ChapterEntity(
                id = "private-numbered-2-5",
                mangaId = privateManga.id,
                sourceChapterKey = "private-numbered-2-5",
                label = "Chapter 2.5",
                chapterKind = "NUMBERED",
                normalizedNumber = "2.5",
                url = "https://example.test/chapter/2-5",
                publishedAtEpochMillis = null,
                firstDetectedAtEpochMillis = 10L,
                notificationPostedAtEpochMillis = null,
            ),
        )
        database.chapterDao().insertIfMissing(
            ChapterEntity(
                id = "private-special",
                mangaId = privateManga.id,
                sourceChapterKey = "private-special",
                label = "Special release",
                chapterKind = "SPECIAL",
                normalizedNumber = null,
                url = "https://example.test/special",
                publishedAtEpochMillis = null,
                firstDetectedAtEpochMillis = 20L,
                notificationPostedAtEpochMillis = null,
            ),
        )

        val summary = repository.observeSecretLibrary().first()
            .single { it.id == privateManga.id }

        assertEquals("example.test", summary.normalizedDomain)
        assertEquals("2.5", summary.latestChapterNumber)
    }

    @Test
    fun restoringLegacyBackupUsesSuccessfulCheckHistoryButNotRegistrationOrCorrections() =
        runBlocking {
            val manga = testManga.copy(createdAtEpochMillis = 10L)
            val snapshot = MangaBackupSnapshot(
                exportedAtEpochMillis = 100L,
                mangas = listOf(
                    MangaBackupEntry(
                        manga = manga,
                        chapters = listOf(
                            backupChapter("found-by-check", 50L),
                            backupChapter("manual-correction", 60L),
                            backupChapter("registered", 10L),
                        ),
                        readingHistory = emptyList(),
                        monitoringSettings = null,
                        checkAttempts = listOf(
                            CheckAttempt(
                                id = "successful-check",
                                mangaId = manga.id,
                                trigger = "AUTOMATIC",
                                startedAtEpochMillis = 40L,
                                finishedAtEpochMillis = 50L,
                                outcome = "SUCCESS",
                                errorCode = null,
                            ),
                        ),
                    ),
                ),
                siteConfigurations = emptyList(),
            )

            repository.restoreBackup(snapshot)

            val eligibilityByKey = repository.observeChapters(manga.id).first()
                .associate { it.sourceChapterKey to it.isForecastEligible }
            assertEquals(
                mapOf(
                    "found-by-check" to true,
                    "manual-correction" to false,
                    "registered" to false,
                ),
                eligibilityByKey,
            )
        }

    @Test
    fun replacingSourceKeepsReadHistoryAndDoesNotQueueExistingChapters() = runBlocking {
        val manga = testManga.copy(
            normalizedDomain = "old.example",
            seriesUrl = "https://old.example/series",
            entryChapterUrl = "https://old.example/chapter/10",
            originalCoverUrl = "https://old.example/cover.jpg",
        )
        repository.registerManga(
            manga = manga,
            initialChapters = listOf(
                numberedChapter("old-10", "10", "https://old.example/chapter/10"),
                numberedChapter("old-9", "9", "https://old.example/chapter/9"),
            ),
            detectedAtEpochMillis = 10L,
        )
        repository.setCustomCoverUri(manga.id, "content://covers/local-cover")
        val oldConfiguration = SiteConfiguration(
            normalizedHost = "old.example",
            parserId = "manual-css",
            formatVersion = 1,
            configJson = "{}",
            updatedAtEpochMillis = 10L,
            validatedAtEpochMillis = 10L,
        )
        repository.saveSiteConfiguration(oldConfiguration)
        val originalChapters = repository.observeChapters(manga.id).first()
        val chapterNine = originalChapters.single { it.normalizedNumber == "9" }
        repository.setChapterReadState(
            chapterId = chapterNine.id,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )
        val originalHistory = repository.observeReadingHistory(chapterNine.id).first()

        assertEquals(
            MangaSourceReplacementResult.REPLACED,
            repository.replaceMangaSource(
                mangaId = manga.id,
                source = MangaSourceUpdate(
                    normalizedDomain = "new.example",
                    seriesUrl = "https://new.example/series",
                    entryChapterUrl = "https://new.example/chapter/10",
                ),
                snapshot = completeSnapshot(
                    numberedChapter(
                        "new-10",
                        "10.0",
                        "https://new.example/chapter/10",
                    ),
                    numberedChapter(
                        "new-9",
                        "9",
                        "https://new.example/chapter/9",
                    ),
                    numberedChapter(
                        "new-11",
                        "11",
                        "https://new.example/chapter/11",
                    ),
                ),
                detectedAtEpochMillis = 30L,
            ),
        )

        val remappedChapters = repository.observeChapters(manga.id).first()
        val remappedChapterNine = remappedChapters.single { it.normalizedNumber == "9" }
        assertEquals(chapterNine.id, remappedChapterNine.id)
        assertEquals("Chapter 9", remappedChapterNine.label)
        assertEquals("https://new.example/chapter/9", remappedChapterNine.url)
        assertTrue(remappedChapterNine.isRead)
        assertEquals(originalHistory, repository.observeReadingHistory(chapterNine.id).first())
        assertTrue(
            repository.observeChapters(manga.id).first()
                .single { it.normalizedNumber == "11" }
                .isRead.not(),
        )
        assertTrue(repository.getPendingChapterNotifications(manga.id).isEmpty())

        val savedManga = repository.observeManga(manga.id).first()
        assertEquals("new.example", savedManga?.normalizedDomain)
        assertEquals("https://new.example/series", savedManga?.seriesUrl)
        assertEquals(manga.title, savedManga?.title)
        assertEquals(manga.originalCoverUrl, savedManga?.originalCoverUrl)
        assertEquals("content://covers/local-cover", savedManga?.customCoverUri)
        assertEquals(oldConfiguration, repository.getSiteConfiguration("old.example"))
        assertTrue(repository.observeMonitoringSettings(manga.id).first()?.isEnabled == true)

        val nextCheck = repository.recordSuccessfulCheck(
            mangaId = manga.id,
            snapshot = completeSnapshot(
                numberedChapter("new-11", "11", "https://new.example/chapter/11"),
                numberedChapter("new-12", "12", "https://new.example/chapter/12"),
            ),
            attempt = checkAttempt(
                id = "source-switch-check",
                startedAt = 40L,
                finishedAt = 50L,
                outcome = "SUCCESS",
                errorCode = null,
                mangaId = manga.id,
            ),
        )
        assertEquals(1, nextCheck.newChapterIds.size)
        assertEquals(
            listOf("12"),
            repository.getPendingChapterNotifications(manga.id).map { it.normalizedNumber },
        )
    }

    @Test
    fun recentChapterFeedExcludesRegistrationBaselineAndReflectsReadState() = runBlocking {
        val manga = testManga.copy(createdAtEpochMillis = 10L)
        repository.registerManga(
            manga = manga,
            initialChapters = listOf(
                numberedChapter("baseline-10", "10", "https://example.test/10"),
            ),
            detectedAtEpochMillis = 10L,
        )
        repository.recordSuccessfulCheck(
            mangaId = manga.id,
            snapshot = completeSnapshot(
                numberedChapter("new-11", "11", "https://example.test/11"),
            ),
            attempt = checkAttempt(
                id = "recent-feed-check",
                startedAt = 15L,
                finishedAt = 20L,
                outcome = "SUCCESS",
                errorCode = null,
                mangaId = manga.id,
            ),
        )

        val recent = repository.observeRecentlyFoundChapters(15L).first()
        assertEquals(1, recent.size)
        assertEquals("Chapter 11", recent.single().chapterLabel)
        assertEquals("https://example.test/11", recent.single().chapterUrl)
        assertEquals("Test manga", recent.single().mangaTitle)
        assertFalse(recent.single().isRead)

        repository.setChapterReadState(
            chapterId = recent.single().chapterId,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.NOVELTIES_SCREEN,
            occurredAtEpochMillis = 30L,
        )
        assertTrue(repository.observeRecentlyFoundChapters(15L).first().single().isRead)
    }

    @Test
    fun discoveredChapterLabelsDropDecorationsAndTrailingSiteText() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(
                numberedChapter(
                    sourceKey = "decorated-chapter",
                    number = "152",
                    url = "https://example.test/152",
                ).copy(label = "Chapter 152🔥 - Read online"),
            ),
            detectedAtEpochMillis = 10L,
            monitoringEnabled = false,
        )

        assertEquals(
            "Chapter 152",
            repository.observeChapters(testManga.id).first().single().label,
        )
    }

    @Test
    fun restoringLegacyBackupCleansChapterLabelWithoutChangingReadState() = runBlocking {
        val manga = testManga.copy(
            id = "backup-label-manga",
            seriesUrl = "https://backup-label.example/series",
            entryChapterUrl = "https://backup-label.example/chapter/152",
            normalizedDomain = "backup-label.example",
        )
        repository.restoreBackup(
            MangaBackupSnapshot(
                exportedAtEpochMillis = 100L,
                mangas = listOf(
                    MangaBackupEntry(
                        manga = manga,
                        chapters = listOf(
                            TrackedChapter(
                                id = "backup-label-chapter",
                                mangaId = manga.id,
                                sourceChapterKey = "chapter-152",
                                label = "Capítulo 152🔥",
                                chapterKind = "NUMBERED",
                                normalizedNumber = "152",
                                url = manga.entryChapterUrl,
                                publishedAtEpochMillis = null,
                                firstDetectedAtEpochMillis = 10L,
                                notificationPostedAtEpochMillis = null,
                                isRead = true,
                            ),
                        ),
                        readingHistory = emptyList(),
                        monitoringSettings = null,
                        checkAttempts = emptyList(),
                    ),
                ),
                siteConfigurations = emptyList(),
            ),
        )

        val imported = repository.observeChapters(manga.id).first().single()
        assertEquals("Capítulo 152", imported.label)
        assertTrue(imported.isRead)
    }

    @Test
    fun recordingCheckAttemptsRetainsOnlyTheLatestHundredPerManga() = runBlocking {
        repository.saveManga(testManga)

        repeat(120) { index ->
            repository.recordCheckAttempt(
                checkAttempt(
                    id = "attempt-$index",
                    startedAt = index.toLong(),
                    finishedAt = index + 1L,
                    outcome = "SUCCESS",
                    errorCode = null,
                ),
            )
        }

        val attempts = repository.observeCheckAttempts(testManga.id).first()

        assertEquals(100, attempts.size)
        assertEquals("attempt-119", attempts.first().id)
        assertEquals("attempt-20", attempts.last().id)
    }

    @Test
    fun restoreRetainsLatestSuccessAndAllEligibleFailuresForCurrentEpisode() = runBlocking {
        val attempts = buildList {
            repeat(160) { index ->
                add(checkAttempt("old-success-$index", index.toLong(), index + 1L, "SUCCESS", null))
            }
            add(checkAttempt("latest-success", 161L, 162L, "SUCCESS", null))
            repeat(5) { index ->
                add(
                    checkAttempt(
                        "site-failure-$index",
                        162L + index,
                        163L + index,
                        "FAILURE",
                        "PAGE_UNAVAILABLE",
                    ),
                )
            }
            repeat(110) { index ->
                add(
                    checkAttempt(
                        "network-failure-$index",
                        167L + index,
                        168L + index,
                        "FAILURE",
                        "NETWORK_ERROR",
                    ),
                )
            }
        }
        repository.restoreBackup(
            MangaBackupSnapshot(
                exportedAtEpochMillis = 300L,
                mangas = listOf(
                    MangaBackupEntry(
                        manga = testManga,
                        chapters = emptyList(),
                        readingHistory = emptyList(),
                        monitoringSettings = null,
                        checkAttempts = attempts,
                    ),
                ),
                siteConfigurations = emptyList(),
            ),
        )

        val retained = repository.observeCheckAttempts(testManga.id).first()
        val signals = repository.observeMonitoringProblem(testManga.id).first()
        val exportedAttempts = repository.createBackupSnapshot(301L).mangas.single().checkAttempts

        assertEquals(106, retained.size)
        assertTrue(retained.any { it.id == "latest-success" })
        assertTrue(retained.any { it.id == "site-failure-0" })
        assertTrue(retained.none { it.id == "old-success-0" })
        assertEquals(5, signals.siteFailureCount)
        assertEquals("site-failure-0", signals.episodeId)
        assertEquals(106, exportedAttempts.size)
    }

    @Test
    fun restoringBackupMergesDataWithoutOverwritingCurrentLibraryAndIsIdempotent() = runBlocking {
        val localManga = testManga.copy(id = "local-manga")
        repository.registerManga(
            manga = localManga,
            initialChapters = listOf(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        )
        val localChapter = repository.observeChapters(localManga.id).first().single()
        repository.setChapterReadState(
            chapterId = localChapter.id,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = localManga.id,
                isEnabled = false,
                lastAttemptAtEpochMillis = 21L,
                lastSuccessAtEpochMillis = 20L,
                lastOutcome = "FAILED",
            ),
        )

        val backupManga = testManga.copy(id = "backup-manga", title = "Backup title")
        val backupOnlyManga = Manga(
            id = "backup-only-manga",
            title = "Another manga",
            originalCoverUrl = null,
            seriesUrl = "https://other.test/series",
            entryChapterUrl = "https://other.test/chapter/5",
            normalizedDomain = "other.test",
            createdAtEpochMillis = 2L,
            updatedAtEpochMillis = 3L,
        )
        val existingChapterFromBackup = TrackedChapter(
            id = "backup-chapter-1",
            mangaId = backupManga.id,
            sourceChapterKey = "chapter-1",
            label = "Chapter 1",
            chapterKind = "NUMBERED",
            normalizedNumber = "1",
            url = "https://example.test/1",
            publishedAtEpochMillis = null,
            firstDetectedAtEpochMillis = 10L,
            notificationPostedAtEpochMillis = null,
            isRead = false,
        )
        val newChapterFromBackup = existingChapterFromBackup.copy(
            id = "backup-chapter-2",
            sourceChapterKey = "chapter-2",
            label = "Chapter 2",
            normalizedNumber = "2",
            url = "https://example.test/2",
            firstDetectedAtEpochMillis = 15L,
            isRead = true,
        )
        val backupOnlyChapter = newChapterFromBackup.copy(
            id = "backup-only-chapter",
            mangaId = backupOnlyManga.id,
            sourceChapterKey = "chapter-5",
            label = "Chapter 5",
            normalizedNumber = "5",
            url = backupOnlyManga.entryChapterUrl,
            isRead = false,
        )
        val backup = MangaBackupSnapshot(
            exportedAtEpochMillis = 100L,
            mangas = listOf(
                MangaBackupEntry(
                    manga = backupManga,
                    chapters = listOf(existingChapterFromBackup, newChapterFromBackup),
                    readingHistory = listOf(
                        ReadingHistoryEntry(
                            id = 1L,
                            chapterId = existingChapterFromBackup.id,
                            action = ReadingAction.UNREAD,
                            origin = "DETAIL_SCREEN",
                            occurredAtEpochMillis = 15L,
                        ),
                        ReadingHistoryEntry(
                            id = 2L,
                            chapterId = newChapterFromBackup.id,
                            action = ReadingAction.READ,
                            origin = "DETAIL_SCREEN",
                            occurredAtEpochMillis = 16L,
                        ),
                    ),
                    monitoringSettings = MonitoringSettings(
                        mangaId = backupManga.id,
                        isEnabled = true,
                        lastAttemptAtEpochMillis = 25L,
                        lastSuccessAtEpochMillis = 24L,
                        lastOutcome = "SUCCESS",
                    ),
                    checkAttempts = listOf(
                        CheckAttempt(
                            id = "backup-attempt",
                            mangaId = backupManga.id,
                            trigger = "MANUAL",
                            startedAtEpochMillis = 25L,
                            finishedAtEpochMillis = 26L,
                            outcome = "SUCCESS",
                            errorCode = null,
                        ),
                    ),
                ),
                MangaBackupEntry(
                    manga = backupOnlyManga,
                    chapters = listOf(backupOnlyChapter),
                    readingHistory = emptyList(),
                    monitoringSettings = null,
                    checkAttempts = emptyList(),
                ),
            ),
            siteConfigurations = listOf(
                SiteConfiguration(
                    normalizedHost = "example.test",
                    parserId = "manual-css",
                    formatVersion = 1,
                    configJson = """{"chapter":"a.chapter"}""",
                    updatedAtEpochMillis = 30L,
                    validatedAtEpochMillis = 29L,
                ),
            ),
        )

        repository.restoreBackup(backup)

        assertEquals(2, repository.observeLibrary().first().size)
        assertEquals(
            localManga.seriesUrl,
            repository.observeLibrary().first()
                .single { it.id == localManga.id }
                .siteConfigurationUrl,
        )
        assertEquals("Test manga", repository.observeManga(localManga.id).first()?.title)
        val restoredChapters = repository.observeChapters(localManga.id).first()
        assertEquals(2, restoredChapters.size)
        assertTrue(restoredChapters.single { it.sourceChapterKey == "chapter-1" }.isRead)
        assertTrue(restoredChapters.single { it.sourceChapterKey == "chapter-2" }.isRead)
        assertFalse(repository.observeLibrary().first().single { it.id == localManga.id }.monitoringEnabled)
        assertEquals(
            listOf(ReadingAction.READ, ReadingAction.UNREAD),
            repository.observeReadingHistory(localChapter.id).first().map { it.action },
        )
        assertEquals("backup-attempt", repository.observeCheckAttempts(localManga.id).first().single().id)
        assertEquals("manual-css", repository.getSiteConfiguration("example.test")?.parserId)
        assertEquals(
            1,
            repository.observeChapters(backupOnlyManga.id).first().size,
        )

        repository.restoreBackup(backup)

        assertEquals(2, repository.observeChapters(localManga.id).first().size)
        assertEquals(2, repository.observeReadingHistory(localChapter.id).first().size)
        assertEquals(1, repository.observeCheckAttempts(localManga.id).first().size)
    }

    @Test
    fun importingLegacyDemonicEvolutionBackupRepairsChapterWithoutChangingReadHistory() = runBlocking {
        val manga = testManga.copy(
            seriesUrl = "https://demonicrevolution.com/",
            entryChapterUrl =
                "https://demonicrevolution.com/manga/demonic-evolution-chapter-146/",
            normalizedDomain = "demonicrevolution.com",
        )
        val chapterUrl =
            "https://demonicrevolution.com/manga/demonic-evolution-chapter-146/"
        val brokenChapter = DiscoveredChapter(
            sourceChapterKey = "demonicrevolution.com:146",
            label = "Chapter 14610 months ago",
            chapterKind = "NUMBERED",
            normalizedNumber = "14610",
            url = chapterUrl,
            publishedAtEpochMillis = null,
        )
        repository.registerManga(manga, listOf(brokenChapter), detectedAtEpochMillis = 10L)
        val savedChapter = repository.observeChapters(manga.id).first().single()
        repository.setChapterReadState(
            chapterId = savedChapter.id,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )

        val backupChapter = TrackedChapter(
            id = "legacy-backup-chapter",
            mangaId = manga.id,
            sourceChapterKey = brokenChapter.sourceChapterKey,
            label = brokenChapter.label,
            chapterKind = brokenChapter.chapterKind,
            normalizedNumber = brokenChapter.normalizedNumber,
            url = brokenChapter.url,
            publishedAtEpochMillis = null,
            firstDetectedAtEpochMillis = 10L,
            notificationPostedAtEpochMillis = null,
            isRead = false,
        )
        repository.restoreBackup(
            MangaBackupSnapshot(
                exportedAtEpochMillis = 30L,
                mangas = listOf(
                    MangaBackupEntry(
                        manga = manga,
                        chapters = listOf(backupChapter),
                        readingHistory = listOf(
                            ReadingHistoryEntry(
                                id = 1L,
                                chapterId = backupChapter.id,
                                action = ReadingAction.READ,
                                origin = ReadingActionOrigin.DETAIL_SCREEN.name,
                                occurredAtEpochMillis = 20L,
                            ),
                        ),
                        monitoringSettings = null,
                        checkAttempts = emptyList(),
                    ),
                ),
                siteConfigurations = emptyList(),
            ),
        )

        val repaired = repository.observeChapters(manga.id).first().single()
        assertEquals(1, repository.observeChapters(manga.id).first().size)
        assertEquals(savedChapter.id, repaired.id)
        assertEquals("146", repaired.normalizedNumber)
        assertEquals(localizedMessage("Chapter 146", "Capítulo 146"), repaired.label)
        assertTrue(repaired.isRead)
        assertEquals(
            listOf(ReadingAction.READ),
            repository.observeReadingHistory(savedChapter.id).first().map { it.action },
        )
    }

    @Test
    fun failedBackupMergeRollsBackPreviouslyInsertedManga() = runBlocking {
        val existingManga = testManga.copy(
            id = "conflicting-id",
            seriesUrl = "https://existing.test/series",
            entryChapterUrl = "https://existing.test/chapter/1",
            normalizedDomain = "existing.test",
        )
        repository.saveManga(existingManga)
        val firstBackupManga = testManga.copy(
            id = "new-backup-manga",
            seriesUrl = "https://new.test/series",
            entryChapterUrl = "https://new.test/chapter/1",
            normalizedDomain = "new.test",
        )
        val conflictingBackupManga = testManga.copy(
            id = existingManga.id,
            seriesUrl = "https://unrelated.test/series",
            entryChapterUrl = "https://unrelated.test/chapter/1",
            normalizedDomain = "unrelated.test",
        )
        val backup = MangaBackupSnapshot(
            exportedAtEpochMillis = 100L,
            mangas = listOf(firstBackupManga, conflictingBackupManga).map { manga ->
                MangaBackupEntry(
                    manga = manga,
                    chapters = emptyList(),
                    readingHistory = emptyList(),
                    monitoringSettings = null,
                    checkAttempts = emptyList(),
                )
            },
            siteConfigurations = emptyList(),
        )

        var failed = false
        try {
            repository.restoreBackup(backup)
        } catch (_: IllegalArgumentException) {
            failed = true
        }

        assertTrue(failed)
        assertEquals(
            listOf(existingManga.id),
            repository.observeLibrary().first().map { it.id },
        )
    }

    @Test
    fun notificationDeliveryIsRecordedOnceWithoutChangingReadingState() = runBlocking {
        repository.saveManga(testManga)
        val chapterId = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        ).newChapterIds.single()

        assertTrue(repository.markChapterNotificationPosted(chapterId, 20L))
        assertFalse(repository.markChapterNotificationPosted(chapterId, 30L))
        val chapter = repository.observeChapters(testManga.id).first().single()

        assertEquals(20L, chapter.notificationPostedAtEpochMillis)
        assertFalse(chapter.isRead)
        assertTrue(repository.observeReadingHistory(chapterId).first().isEmpty())
    }

    @Test
    fun notificationReadActionUpdatesThePersistentReadStateAndHistory() = runBlocking {
        repository.saveManga(testManga)
        val chapterId = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        ).newChapterIds.single()

        assertTrue(
            repository.setChapterReadState(
                chapterId = chapterId,
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.NOTIFICATION_ACTION,
                occurredAtEpochMillis = 20L,
            ),
        )
        assertFalse(
            repository.setChapterReadState(
                chapterId = chapterId,
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.NOTIFICATION_ACTION,
                occurredAtEpochMillis = 30L,
            ),
        )

        assertTrue(repository.observeChapters(testManga.id).first().single().isRead)
        assertEquals(ReadingAction.READ, repository.observeReadingHistory(chapterId).first().single().action)
        assertEquals(
            ReadingActionOrigin.NOTIFICATION_ACTION.name,
            repository.observeReadingHistory(chapterId).first().single().origin,
        )
    }

    @Test
    fun bulkReadStateUpdatesOnlyChangedChaptersAndRecordsItsOrigin() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-1"), testChapter("chapter-2")),
            detectedAtEpochMillis = 10L,
        )
        val chapterIds = repository.observeChapters(testManga.id).first()
            .associate { it.sourceChapterKey to it.id }

        assertEquals(
            2,
            repository.setMangaReadState(
                mangaIds = setOf(testManga.id),
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.LIBRARY_BULK_ACTION,
                occurredAtEpochMillis = 20L,
            ),
        )
        assertEquals(
            0,
            repository.setMangaReadState(
                mangaIds = setOf(testManga.id),
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.LIBRARY_BULK_ACTION,
                occurredAtEpochMillis = 30L,
            ),
        )
        assertTrue(repository.observeChapters(testManga.id).first().all { it.isRead })
        chapterIds.values.forEach { chapterId ->
            val history = repository.observeReadingHistory(chapterId).first()
            assertEquals(1, history.size)
            assertEquals(ReadingAction.READ, history.single().action)
            assertEquals(ReadingActionOrigin.LIBRARY_BULK_ACTION.name, history.single().origin)
            assertEquals(20L, history.single().occurredAtEpochMillis)
        }
    }

    @Test
    fun setChapterReadStatesUpdatesAndRecordsEveryChangedChapterAtomically() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(
                testChapter("chapter-12"),
                testChapter("chapter-extra"),
                testChapter("chapter-11"),
            ),
            detectedAtEpochMillis = 10L,
        )
        val chapterIds = repository.observeChapters(testManga.id).first()
            .associate { it.sourceChapterKey to it.id }
        val selectedAndOlder = listOf(
            chapterIds.getValue("chapter-extra"),
            chapterIds.getValue("chapter-11"),
        )

        assertEquals(
            selectedAndOlder,
            repository.setChapterReadStates(
                chapterIds = selectedAndOlder,
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.DETAIL_SCREEN,
                occurredAtEpochMillis = 20L,
            ),
        )
        assertFalse(
            repository.observeChapters(testManga.id).first()
                .single { it.sourceChapterKey == "chapter-12" }.isRead,
        )
        selectedAndOlder.forEach { chapterId ->
            assertTrue(
                repository.observeChapters(testManga.id).first()
                    .single { it.id == chapterId }.isRead,
            )
            val history = repository.observeReadingHistory(chapterId).first()
            assertEquals(listOf(ReadingAction.READ), history.map(ReadingHistoryEntry::action))
            assertEquals(
                ReadingActionOrigin.DETAIL_SCREEN.name,
                history.single().origin,
            )
            assertEquals(20L, history.single().occurredAtEpochMillis)
        }

        assertEquals(
            selectedAndOlder,
            repository.setChapterReadStates(
                chapterIds = selectedAndOlder,
                action = ReadingAction.UNREAD,
                origin = ReadingActionOrigin.DETAIL_SCREEN,
                occurredAtEpochMillis = 30L,
            ),
        )
        selectedAndOlder.forEach { chapterId ->
            assertEquals(
                listOf(ReadingAction.UNREAD, ReadingAction.READ),
                repository.observeReadingHistory(chapterId).first().map(ReadingHistoryEntry::action),
            )
        }
    }

    @Test
    fun setChapterReadStatesRollsBackAllChangesIfAnyChapterIsUnknown() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        )
        val chapterId = repository.observeChapters(testManga.id).first().single().id
        var failed = false

        try {
            repository.setChapterReadStates(
                chapterIds = listOf(chapterId, "missing-chapter"),
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.DETAIL_SCREEN,
                occurredAtEpochMillis = 20L,
            )
        } catch (_: IllegalStateException) {
            failed = true
        }

        assertTrue(failed)
        assertFalse(repository.observeChapters(testManga.id).first().single().isRead)
        assertTrue(repository.observeReadingHistory(chapterId).first().isEmpty())
    }

    @Test
    fun removingMangaAtomicallyRemovesItsChaptersHistoryAndMonitoringData() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        )
        val chapterId = repository.observeChapters(testManga.id).first().single().id
        repository.setChapterReadState(
            chapterId = chapterId,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )
        repository.recordCheckAttempt(
            CheckAttempt(
                id = "attempt-to-remove",
                mangaId = testManga.id,
                trigger = "MANUAL",
                startedAtEpochMillis = 30L,
                finishedAtEpochMillis = 40L,
                outcome = "SUCCESS",
                errorCode = null,
            ),
        )
        val retainedManga = testManga.copy(
            id = "manga-2",
            title = "Retained manga",
            seriesUrl = "https://example.test/other-series",
            entryChapterUrl = "https://example.test/other/1",
        )
        repository.registerManga(
            manga = retainedManga,
            initialChapters = listOf(testChapter("other-chapter-1")),
            detectedAtEpochMillis = 50L,
        )

        assertEquals(1, repository.removeMangas(setOf(testManga.id)))
        assertEquals(
            listOf("Retained manga"),
            repository.observeLibrary().first().map { it.title },
        )
        assertTrue(repository.observeChapters(testManga.id).first().isEmpty())
        assertTrue(repository.observeReadingHistory(chapterId).first().isEmpty())
        assertNull(repository.observeMonitoringSettings(testManga.id).first())
        assertTrue(repository.observeCheckAttempts(testManga.id).first().isEmpty())
        assertEquals(0, repository.removeMangas(setOf(testManga.id)))
        assertEquals(1, repository.observeChapters(retainedManga.id).first().size)
    }

    @Test
    fun refreshingChaptersPreservesExistingReadStateAndNewChaptersStartUnread() = runBlocking {
        repository.saveManga(testManga)
        val firstChapter = testChapter(sourceChapterKey = "chapter-1")
            .copy(publishedAtEpochMillis = 5L)
        val originalId = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(firstChapter),
            detectedAtEpochMillis = 10L,
        ).newChapterIds.single()
        repository.setChapterReadState(
            chapterId = originalId,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )

        val refresh = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(
                firstChapter.copy(
                    label = "Chapter 1 revised",
                    url = "https://example.test/1-new",
                    publishedAtEpochMillis = null,
                ),
                testChapter(sourceChapterKey = "chapter-2"),
            ),
            detectedAtEpochMillis = 40L,
        )

        val chapters = repository.observeChapters(testManga.id).first()
        val refreshedOldChapter = chapters.single { it.sourceChapterKey == "chapter-1" }
        val newChapter = chapters.single { it.sourceChapterKey == "chapter-2" }

        assertEquals(1, refresh.newChapterIds.size)
        assertFalse(refresh.newChapterIds.contains(originalId))
        assertEquals("Chapter 1", refreshedOldChapter.label)
        assertEquals("https://example.test/1-new", refreshedOldChapter.url)
        assertEquals(5L, refreshedOldChapter.publishedAtEpochMillis)
        assertTrue(refreshedOldChapter.isRead)
        assertFalse(newChapter.isRead)
        assertEquals(1, repository.observeUnreadCount(testManga.id).first())

        val repeatedSync = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(
                firstChapter.copy(
                    label = "Chapter 1 revised",
                    url = "https://example.test/1-new",
                    publishedAtEpochMillis = null,
                ),
                testChapter(sourceChapterKey = "chapter-2"),
            ),
            detectedAtEpochMillis = 50L,
        )
        assertTrue(repeatedSync.newChapterIds.isEmpty())
        assertTrue(
            repository.observeChapters(testManga.id).first()
                .single { it.sourceChapterKey == "chapter-1" }
                .isRead,
        )
    }

    @Test
    fun equalDetectionTimesUseChapterNumberForStableNewestFirstOrdering() = runBlocking {
        repository.saveManga(testManga)
        repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(
                testChapter("chapter-1"),
                testChapter("chapter-2"),
                testChapter("chapter-10"),
            ),
            detectedAtEpochMillis = 100L,
        )

        assertEquals(
            listOf("Chapter 10", "Chapter 2", "Chapter 1"),
            repository.observeChapters(testManga.id).first().map { it.label },
        )
        assertEquals(
            "Chapter 10",
            repository.observeLibrary().first().single().latestChapterLabel,
        )
    }

    @Test
    fun laterDetectionOfOlderNumberDoesNotChangeNewestChapter() = runBlocking {
        repository.saveManga(testManga)
        repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-10")),
            detectedAtEpochMillis = 100L,
        )
        repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-9")),
            detectedAtEpochMillis = 200L,
        )

        val libraryManga = repository.observeLibrary().first().single()
        assertEquals("Chapter 10", libraryManga.latestChapterLabel)
        assertEquals(100L, libraryManga.latestChapterAtEpochMillis)
        assertEquals(
            listOf("Chapter 10", "Chapter 9"),
            repository.observeChapters(testManga.id).first().map { it.label },
        )
    }

    @Test
    fun successfulCheckAtomicallyPersistsSnapshotAndAttemptWithoutResettingReadState() = runBlocking {
        repository.saveManga(testManga)
        val existingChapterId = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        ).newChapterIds.single()
        repository.setChapterReadState(
            chapterId = existingChapterId,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )

        val result = repository.recordSuccessfulCheck(
            mangaId = testManga.id,
            snapshot = completeSnapshot(
                testChapter("chapter-1"),
                testChapter("chapter-2"),
            ),
            attempt = CheckAttempt(
                id = "success-1",
                mangaId = testManga.id,
                trigger = "AUTOMATIC",
                startedAtEpochMillis = 30L,
                finishedAtEpochMillis = 40L,
                outcome = "SUCCESS",
                errorCode = null,
            ),
        )

        assertEquals(1, result.newChapterIds.size)
        assertEquals(2, repository.observeChapters(testManga.id).first().size)
        assertTrue(
            repository.observeChapters(testManga.id).first()
                .single { it.sourceChapterKey == "chapter-1" }
                .isRead,
        )
        assertFalse(
            repository.observeChapters(testManga.id).first()
                .single { it.sourceChapterKey == "chapter-2" }
                .isRead,
        )
        val savedChapters = repository.observeChapters(testManga.id).first()
        assertFalse(savedChapters.single { it.sourceChapterKey == "chapter-1" }.isForecastEligible)
        assertTrue(savedChapters.single { it.sourceChapterKey == "chapter-2" }.isForecastEligible)
        assertEquals(40L, repository.observeMonitoringSettings(testManga.id).first()?.lastSuccessAtEpochMillis)
        val libraryManga = repository.observeLibrary().first().single()
        assertEquals(1, libraryManga.unreadChapterCount)
        assertEquals(1, libraryManga.newUnreadChapterCount)
        assertEquals("SUCCESS", repository.observeCheckAttempts(testManga.id).first().single().outcome)
    }

    @Test
    fun monitoringProblemQueryCountsOnlyEligibleFailuresAfterTheLatestSuccess() = runBlocking {
        repository.saveManga(testManga)
        val networkOnlyManga = testManga.copy(
            id = "network-only-manga",
            title = "Network only",
            seriesUrl = "https://example.test/manga/network-only",
            entryChapterUrl = "https://example.test/manga/network-only/chapter-1",
        )
        repository.saveManga(networkOnlyManga)

        repository.recordCheckAttempt(checkAttempt("success-before-failures", 100L, 110L, "SUCCESS", null))
        repository.recordCheckAttempt(checkAttempt("network-failure", 120L, 130L, "FAILURE", "NETWORK_ERROR"))
        repository.recordCheckAttempt(checkAttempt("server-failure-1", 140L, 141L, "FAILURE", "PAGE_UNAVAILABLE"))
        repository.recordCheckAttempt(checkAttempt("server-failure-2", 150L, 151L, "FAILURE", "HTTP_ERROR"))
        repository.recordCheckAttempt(checkAttempt("parse-failure", 160L, 161L, "FAILURE", "INVALID_HTML"))
        repository.recordCheckAttempt(
            checkAttempt(
                "incomplete-failure",
                170L,
                171L,
                "INCOMPLETE_LIST",
                "INCOMPLETE_CHAPTER_LIST",
            ),
        )
        repository.recordCheckAttempt(
            checkAttempt(
                "automatic-verification-block",
                175L,
                176L,
                "FAILURE",
                "AUTOMATIC_VERIFICATION_BLOCKED",
            ),
        )
        repository.recordCheckAttempt(
            checkAttempt(
                id = "network-only",
                startedAt = 120L,
                finishedAt = 130L,
                outcome = "FAILURE",
                errorCode = "NETWORK_ERROR",
                mangaId = networkOnlyManga.id,
            ),
        )

        val problemSignals = repository.observeMonitoringProblem(testManga.id).first()
        val networkSignals = repository.observeMonitoringProblem(networkOnlyManga.id).first()

        assertEquals(5, problemSignals.siteFailureCount)
        assertEquals(110L, problemSignals.lastSuccessAtEpochMillis)
        assertEquals("server-failure-1", problemSignals.episodeId)
        assertEquals(141L, problemSignals.firstSiteFailureAtEpochMillis)
        assertEquals("AUTOMATIC_VERIFICATION_BLOCKED", problemSignals.latestSiteFailureErrorCode)
        assertEquals(0, networkSignals.siteFailureCount)
        assertNull(networkSignals.episodeId)
        assertNull(networkSignals.latestSiteFailureErrorCode)

        repository.recordCheckAttempt(checkAttempt("server-failure-3", 180L, 181L, "FAILURE", "NO_MATCH"))
        assertEquals(6, repository.observeMonitoringProblem(testManga.id).first().siteFailureCount)
        assertEquals(
            "NO_MATCH",
            repository.observeMonitoringProblem(testManga.id).first().latestSiteFailureErrorCode,
        )

        repository.recordCheckAttempt(checkAttempt("success-resets-episode", 190L, 200L, "SUCCESS", null))
        val resetSignals = repository.observeMonitoringProblem(testManga.id).first()
        assertEquals(0, resetSignals.siteFailureCount)
        assertNull(resetSignals.episodeId)
        assertNull(resetSignals.latestSiteFailureErrorCode)
        assertEquals(200L, resetSignals.lastSuccessAtEpochMillis)
    }

    @Test
    fun metadataRefreshFillsMissingFieldsWithoutReplacingSavedValues() = runBlocking {
        val mangaWithMissingMetadata = testManga.copy(
            id = "manga-with-missing-metadata",
            title = "",
            originalCoverUrl = null,
            seriesUrl = null,
        )
        repository.saveManga(mangaWithMissingMetadata)

        assertTrue(
            repository.fillMissingMangaMetadata(
                mangaId = mangaWithMissingMetadata.id,
                metadata = MangaMetadataUpdate(
                    title = "Recovered title",
                    originalCoverUrl = "https://cdn.example.test/recovered-cover.jpg",
                    seriesUrl = "https://example.test/recovered-series",
                ),
                updatedAtEpochMillis = 40L,
            ),
        )
        assertEquals(
            mangaWithMissingMetadata.copy(
                title = "Recovered title",
                originalCoverUrl = "https://cdn.example.test/recovered-cover.jpg",
                seriesUrl = "https://example.test/recovered-series",
                updatedAtEpochMillis = 40L,
            ),
            repository.observeManga(mangaWithMissingMetadata.id).first(),
        )
        assertEquals(
            "https://cdn.example.test/recovered-cover.jpg",
            repository.observeLibrary().first()
                .single { it.id == mangaWithMissingMetadata.id }
                .originalCoverUrl,
        )

        assertFalse(
            repository.fillMissingMangaMetadata(
                mangaId = mangaWithMissingMetadata.id,
                metadata = MangaMetadataUpdate(
                    title = "Different title",
                    originalCoverUrl = "https://cdn.example.test/other-cover.jpg",
                    seriesUrl = "https://example.test/other-series",
                ),
                updatedAtEpochMillis = 50L,
            ),
        )
        assertEquals(
            "Recovered title",
            repository.observeManga(mangaWithMissingMetadata.id).first()?.title,
        )

        val existingManga = testManga.copy(
            originalCoverUrl = "https://cdn.example.test/existing-cover.jpg",
        )
        repository.saveManga(existingManga)
        assertFalse(
            repository.fillMissingMangaMetadata(
                mangaId = existingManga.id,
                metadata = MangaMetadataUpdate(
                    title = "Replacement title",
                    originalCoverUrl = "https://cdn.example.test/replacement.jpg",
                    seriesUrl = "https://example.test/replacement-series",
                ),
                updatedAtEpochMillis = 60L,
            ),
        )
        assertEquals(existingManga, repository.observeManga(existingManga.id).first())
    }

    @Test
    fun pendingChapterNotificationsSurviveReopenAndAreClearedAfterDeliveryOrRead() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        )
        assertTrue(repository.getPendingChapterNotifications(testManga.id).isEmpty())

        val firstNewChapterId = repository.recordSuccessfulCheck(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-1"), testChapter("chapter-2")),
            attempt = CheckAttempt(
                id = "success-1",
                mangaId = testManga.id,
                trigger = "AUTOMATIC",
                startedAtEpochMillis = 20L,
                finishedAtEpochMillis = 30L,
                outcome = "SUCCESS",
                errorCode = null,
            ),
        ).newChapterIds.single()
        assertEquals(
            listOf(firstNewChapterId),
            repository.getPendingChapterNotifications(testManga.id).map { it.id },
        )

        database.close()
        database = openDatabase()
        repository = newRepository()
        assertEquals(
            listOf(firstNewChapterId),
            repository.getPendingChapterNotifications(testManga.id).map { it.id },
        )
        assertTrue(repository.markChapterNotificationPosted(firstNewChapterId, 40L))
        assertTrue(repository.getPendingChapterNotifications(testManga.id).isEmpty())

        val secondNewChapterId = repository.recordSuccessfulCheck(
            mangaId = testManga.id,
            snapshot = completeSnapshot(
                testChapter("chapter-1"),
                testChapter("chapter-2"),
                testChapter("chapter-3"),
            ),
            attempt = CheckAttempt(
                id = "success-2",
                mangaId = testManga.id,
                trigger = "AUTOMATIC",
                startedAtEpochMillis = 50L,
                finishedAtEpochMillis = 60L,
                outcome = "SUCCESS",
                errorCode = null,
            ),
        ).newChapterIds.single()
        assertTrue(
            repository.setChapterReadState(
                chapterId = secondNewChapterId,
                action = ReadingAction.READ,
                origin = ReadingActionOrigin.DETAIL_SCREEN,
                occurredAtEpochMillis = 70L,
            ),
        )
        assertTrue(repository.getPendingChapterNotifications(testManga.id).isEmpty())
    }

    @Test
    fun mangaConfigurationMonitoringAndCheckAttemptsSurviveDatabaseReopen() = runBlocking {
        repository.saveManga(testManga)
        repository.saveSiteConfiguration(
            SiteConfiguration(
                normalizedHost = "example.test",
                parserId = "manual-css",
                formatVersion = 2,
                configJson = """{"chapter":"a.chapter"}""",
                updatedAtEpochMillis = 100L,
                validatedAtEpochMillis = 90L,
            ),
        )
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = testManga.id,
                isEnabled = true,
                lastAttemptAtEpochMillis = 80L,
                lastSuccessAtEpochMillis = 70L,
                lastOutcome = "SUCCESS",
            ),
        )
        repository.recordCheckAttempt(
            CheckAttempt(
                id = "attempt-1",
                mangaId = testManga.id,
                trigger = "MANUAL",
                startedAtEpochMillis = 60L,
                finishedAtEpochMillis = 65L,
                outcome = "SUCCESS",
                errorCode = null,
            ),
        )

        database.close()
        database = openDatabase()
        repository = newRepository()

        assertEquals("manual-css", repository.getSiteConfiguration("example.test")?.parserId)
        assertTrue(repository.observeMonitoringSettings(testManga.id).first()?.isEnabled == true)
        assertEquals(
            "attempt-1",
            repository.observeCheckAttempts(testManga.id).first().single().id,
        )

        repository.setMonitoringEnabled(testManga.id, isEnabled = false)
        val paused = repository.observeMonitoringSettings(testManga.id).first()
        assertFalse(paused?.isEnabled == true)
        assertEquals(80L, paused?.lastAttemptAtEpochMillis)
        assertEquals(70L, paused?.lastSuccessAtEpochMillis)
    }

    @Test
    fun migrationFromVersionOnePreservesTrackingAndRenamesConfigurationTables() = runBlocking {
        database.close()
        createVersionOneDatabase()
        database = openDatabase()

        val migratedConfiguration = database.siteConfigurationDao().getByHost("example.test")
        val migratedSettings = database.monitoringSettingsDao().getByMangaId("legacy-manga")
        val migratedReadState = database.readingStateDao().get("legacy-chapter")
        val migratedChapter =
            repositoryAfterMigration().observeChapters("legacy-manga").first().single()

        val migratedManga = database.mangaDao().getById("legacy-manga")
        assertEquals("Legacy manga", migratedManga?.title)
        assertNull(migratedManga?.customCoverUri)
        assertEquals("READING", migratedManga?.status)
        assertEquals(false, migratedManga?.isFavorite)
        assertEquals("""{"chapter":"a.chapter"}""", migratedConfiguration?.configJson)
        assertTrue(migratedSettings?.isEnabled == true)
        assertTrue(migratedReadState?.isRead == true)
        assertTrue(migratedChapter.isRead)
        assertEquals(
            ReadingAction.READ,
            repositoryAfterMigration().observeReadingHistory("legacy-chapter").first().single().action,
        )
        assertEquals(
            "SUCCESS",
            repositoryAfterMigration().observeCheckAttempts("legacy-manga").first().single().outcome,
        )
        assertNull(database.siteConfigurationDao().getByHost("missing.test"))
        assertNotNull(database.monitoringSettingsDao().getByMangaId("legacy-manga"))
    }

    @Test
    fun chapterLabelMigrationPreservesReadStateAndHistory() = runBlocking {
        repository.registerManga(
            manga = testManga,
            initialChapters = listOf(
                numberedChapter("legacy-decorated", "152", "https://example.test/152"),
            ),
            detectedAtEpochMillis = 10L,
            monitoringEnabled = false,
        )
        val chapter = repository.observeChapters(testManga.id).first().single()
        repository.setChapterReadState(
            chapterId = chapter.id,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )
        database.chapterDao().updateMetadata(
            chapterId = chapter.id,
            label = "Chapter 152🔥 - Read online",
            chapterKind = "NUMBERED",
            normalizedNumber = "152",
            url = chapter.url,
            publishedAtEpochMillis = null,
            previewImageUrl = null,
        )
        val historyBeforeMigration = repository.observeReadingHistory(chapter.id).first()

        MIGRATION_5_6.migrate(database.openHelper.writableDatabase)

        val migratedChapter = repository.observeChapters(testManga.id).first().single()
        assertEquals("Chapter 152", migratedChapter.label)
        assertTrue(migratedChapter.isRead)
        assertEquals(historyBeforeMigration, repository.observeReadingHistory(chapter.id).first())
    }

    @Test
    fun chapterLabelMigrationRepairsLegacyDemonicEvolutionNumberFromUrl() = runBlocking {
        val manga = testManga.copy(
            id = "demonic-evolution",
            seriesUrl = "https://demonicrevolution.com/",
            entryChapterUrl =
                "https://demonicrevolution.com/manga/demonic-evolution-chapter-146/",
            normalizedDomain = "demonicrevolution.com",
        )
        repository.registerManga(
            manga = manga,
            initialChapters = listOf(
                DiscoveredChapter(
                    sourceChapterKey = "demonicrevolution.com:146",
                    label = "Chapter 14610 months ago",
                    chapterKind = "NUMBERED",
                    normalizedNumber = "14610",
                    url = manga.entryChapterUrl,
                    publishedAtEpochMillis = null,
                ),
            ),
            detectedAtEpochMillis = 10L,
            monitoringEnabled = false,
        )
        val chapter = repository.observeChapters(manga.id).first().single()
        repository.setChapterReadState(
            chapterId = chapter.id,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 20L,
        )

        MIGRATION_5_6.migrate(database.openHelper.writableDatabase)

        val repaired = repository.observeChapters(manga.id).first().single()
        assertEquals("146", repaired.normalizedNumber)
        assertEquals(localizedMessage("Chapter 146", "Capítulo 146"), repaired.label)
        assertTrue(repaired.isRead)
        assertEquals(
            listOf(ReadingAction.READ),
            repository.observeReadingHistory(chapter.id).first().map { it.action },
        )
    }

    @Test
    fun releaseForecastMigrationPreservesRowsAndDefaultsLegacyChaptersToIneligible() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(6) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE `manga` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `createdAtEpochMillis` INTEGER NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                CREATE TABLE `chapter` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `mangaId` TEXT NOT NULL,
                                    `firstDetectedAtEpochMillis` INTEGER NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                CREATE TABLE `check_attempt` (
                                    `mangaId` TEXT NOT NULL,
                                    `startedAtEpochMillis` INTEGER NOT NULL,
                                    `finishedAtEpochMillis` INTEGER,
                                    `outcome` TEXT NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                "INSERT INTO `manga` VALUES ('legacy-manga', 10)",
                            )
                            db.execSQL(
                                "INSERT INTO `chapter` VALUES " +
                                    "('found-by-check', 'legacy-manga', 50), " +
                                    "('registered', 'legacy-manga', 10), " +
                                    "('manual-correction', 'legacy-manga', 60)",
                            )
                            db.execSQL(
                                "INSERT INTO `check_attempt` VALUES " +
                                    "('legacy-manga', 40, 50, 'SUCCESS')",
                            )
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        try {
            val migrationDatabase = helper.writableDatabase

            MIGRATION_6_7.migrate(migrationDatabase)

            migrationDatabase.query(
                """
                SELECT `id`, `isForecastEligible`
                FROM `chapter`
                ORDER BY `id` ASC
                """.trimIndent(),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                val eligibilityById = buildMap {
                    do {
                        put(cursor.getString(0), cursor.getInt(1) == 1)
                    } while (cursor.moveToNext())
                }
                assertEquals(
                    mapOf(
                        "found-by-check" to true,
                        "manual-correction" to false,
                        "registered" to false,
                    ),
                    eligibilityById,
                )
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun ratingMigrationPreservesMangaRowsAndDefaultsToNoRating() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(7) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE `manga` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `title` TEXT NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                "INSERT INTO `manga` VALUES ('legacy-manga', 'Legacy manga')",
                            )
                        }

                        @Test
                        fun secretMigrationPreservesRowsAndSeedsPrivateSources() {
                            val helper = FrameworkSQLiteOpenHelperFactory().create(
                                SupportSQLiteOpenHelper.Configuration.builder(context)
                                    .name(null)
                                    .callback(
                                        object : SupportSQLiteOpenHelper.Callback(8) {
                                            override fun onCreate(db: SupportSQLiteDatabase) {
                                                db.execSQL(
                                                    """
                                                    CREATE TABLE `manga` (
                                                        `id` TEXT NOT NULL PRIMARY KEY,
                                                        `title` TEXT NOT NULL,
                                                        `originalCoverUrl` TEXT,
                                                        `seriesUrl` TEXT,
                                                        `entryChapterUrl` TEXT NOT NULL,
                                                        `normalizedDomain` TEXT NOT NULL,
                                                        `createdAtEpochMillis` INTEGER NOT NULL,
                                                        `updatedAtEpochMillis` INTEGER NOT NULL,
                                                        `customCoverUri` TEXT,
                                                        `status` TEXT NOT NULL DEFAULT 'READING',
                                                        `isFavorite` INTEGER NOT NULL DEFAULT 0,
                                                        `rating` INTEGER
                                                    )
                                                    """.trimIndent(),
                                                )
                                                db.execSQL(
                                                    """
                                                    CREATE UNIQUE INDEX `index_manga_normalizedDomain_seriesUrl`
                                                    ON `manga` (`normalizedDomain`, `seriesUrl`)
                                                    """.trimIndent(),
                                                )
                                                db.execSQL(
                                                    """
                                                    CREATE TABLE `chapter` (
                                                        `id` TEXT NOT NULL PRIMARY KEY,
                                                        `mangaId` TEXT NOT NULL,
                                                        `sourceChapterKey` TEXT NOT NULL,
                                                        `label` TEXT NOT NULL,
                                                        `chapterKind` TEXT NOT NULL,
                                                        `normalizedNumber` TEXT,
                                                        `url` TEXT NOT NULL,
                                                        `publishedAtEpochMillis` INTEGER,
                                                        `firstDetectedAtEpochMillis` INTEGER NOT NULL,
                                                        `notificationPostedAtEpochMillis` INTEGER,
                                                        `isForecastEligible` INTEGER NOT NULL DEFAULT 0
                                                    )
                                                    """.trimIndent(),
                                                )
                                                db.execSQL(
                                                    """
                                                    CREATE TABLE `monitoring_settings` (
                                                        `mangaId` TEXT NOT NULL PRIMARY KEY,
                                                        `isEnabled` INTEGER NOT NULL,
                                                        `lastAttemptAtEpochMillis` INTEGER,
                                                        `lastSuccessAtEpochMillis` INTEGER,
                                                        `lastOutcome` TEXT
                                                    )
                                                    """.trimIndent(),
                                                )
                                                db.execSQL(
                                                    """
                                                    INSERT INTO `manga` (
                                                        `id`, `title`, `originalCoverUrl`, `seriesUrl`,
                                                        `entryChapterUrl`, `normalizedDomain`,
                                                        `createdAtEpochMillis`, `updatedAtEpochMillis`,
                                                        `customCoverUri`, `status`, `isFavorite`, `rating`
                                                    ) VALUES (
                                                        'legacy-bakai', 'Legacy title', NULL,
                                                        'https://bakai.org/series/', 'https://bakai.org/chapter/1',
                                                        'bakai.org', 1, 2, NULL, 'READING', 0, NULL
                                                    )
                                                    """.trimIndent(),
                                                )
                                            }

                                            override fun onUpgrade(
                                                db: SupportSQLiteDatabase,
                                                oldVersion: Int,
                                                newVersion: Int,
                                            ) = Unit
                                        },
                                    )
                                    .build(),
                            )
                            try {
                                val migrationDatabase = helper.writableDatabase
                                MIGRATION_8_9.migrate(migrationDatabase)
                                MIGRATION_9_10.migrate(migrationDatabase)
                                MIGRATION_10_11.migrate(migrationDatabase)

                                migrationDatabase.query(
                                    "SELECT `title`, `isSecret`, `secretSiteKey`, `isMuted` FROM `manga` WHERE `id` = 'legacy-bakai'",
                                ).use { cursor ->
                                    assertTrue(cursor.moveToFirst())
                                    assertEquals("Legacy title", cursor.getString(0))
                                    assertEquals(1, cursor.getInt(1))
                                    assertTrue(cursor.isNull(2))
                                    assertEquals(0, cursor.getInt(3))
                                }
                                migrationDatabase.query(
                                    "SELECT `isSecret`, `secretSiteKey` FROM `manga` WHERE `id` = 'secret-site-bakai'",
                                ).use { cursor ->
                                    assertTrue(cursor.moveToFirst())
                                    assertEquals(1, cursor.getInt(0))
                                    assertEquals("bakai", cursor.getString(1))
                                }
                                migrationDatabase.query(
                                    "SELECT `isEnabled` FROM `monitoring_settings` WHERE `mangaId` = 'secret-site-mundo-hentai'",
                                ).use { cursor ->
                                    assertTrue(cursor.moveToFirst())
                                    assertEquals(1, cursor.getInt(0))
                                }
                                migrationDatabase.query(
                                    "SELECT `title`, `isSecret`, `secretSiteKey` FROM `manga` WHERE `id` = 'legacy-bakai'",
                                ).use { cursor ->
                                    assertTrue(cursor.moveToFirst())
                                    assertEquals("Legacy title", cursor.getString(0))
                                    assertEquals(1, cursor.getInt(1))
                                    assertTrue(cursor.isNull(2))
                                }
                            } finally {
                                helper.close()
                            }
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        try {
            val migrationDatabase = helper.writableDatabase

            MIGRATION_7_8.migrate(migrationDatabase)

            migrationDatabase.query(
                "SELECT `id`, `title`, `rating` FROM `manga`",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy-manga", cursor.getString(0))
                assertEquals("Legacy manga", cursor.getString(1))
                assertTrue(cursor.isNull(2))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun customCoverIsPersistedWithoutReplacingTheOriginalCover() = runBlocking {
        val manga = testManga.copy(
            originalCoverUrl = "https://cdn.example.test/original-cover.jpg",
        )
        repository.saveManga(manga)

        assertTrue(
            repository.setCustomCoverUri(
                mangaId = manga.id,
                uri = "content://images/custom-cover",
            ),
        )
        val savedManga = repository.observeManga(manga.id).first()
        val summary = repository.observeLibrary().first().single()

        assertEquals("content://images/custom-cover", savedManga?.customCoverUri)
        assertEquals("content://images/custom-cover", savedManga?.coverImageUri)
        assertEquals(manga.originalCoverUrl, savedManga?.originalCoverUrl)
        assertEquals("content://images/custom-cover", summary.customCoverUri)
        assertEquals("content://images/custom-cover", summary.coverImageUri)
        assertFalse(repository.setCustomCoverUri("missing-manga", "content://images/other"))
    }

    @Test
    fun updatingMangaStatusAndFavoriteLeavesMonitoringAndItsHistoryUntouched() = runBlocking {
        repository.saveManga(testManga)
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = testManga.id,
                isEnabled = true,
                lastAttemptAtEpochMillis = 80L,
                lastSuccessAtEpochMillis = 70L,
                lastOutcome = "SUCCESS",
            ),
        )

        assertTrue(
            repository.updateMangaTrackingState(
                mangaId = testManga.id,
                status = MangaStatus.PAUSED,
                isFavorite = true,
            ),
        )
        assertTrue(repository.observeMonitoringSettings(testManga.id).first()?.isEnabled == true)

        assertTrue(
            repository.updateMangaTrackingState(
                mangaId = testManga.id,
                status = MangaStatus.COMPLETED,
                isFavorite = true,
            ),
        )

        val manga = repository.observeManga(testManga.id).first()
        val settings = repository.observeMonitoringSettings(testManga.id).first()
        assertEquals(MangaStatus.COMPLETED, manga?.status)
        assertTrue(manga?.isFavorite == true)
        assertTrue(settings?.isEnabled == true)
        assertEquals(80L, settings?.lastAttemptAtEpochMillis)
        assertEquals(70L, settings?.lastSuccessAtEpochMillis)
    }

    @Test
    fun mangaRatingIsPersistedAndCanBeRemoved() = runBlocking {
        repository.saveManga(testManga)

        assertTrue(repository.setMangaRating(testManga.id, 4))

        val rated = repository.observeManga(testManga.id).first()
        val ratedSummary = repository.observeLibrary().first().single()
        assertEquals(4, rated?.rating)
        assertEquals(4, ratedSummary.rating)

        assertTrue(repository.setMangaRating(testManga.id, null))
        assertNull(repository.observeManga(testManga.id).first()?.rating)
        assertNull(repository.observeLibrary().first().single().rating)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.setMangaRating(testManga.id, 6) }
        }
        Unit
    }

    @Test
    fun pausedAndCompletedMonitoringReactivationPreservesHistoryAndIsIdempotent() = runBlocking {
        val completedManga = testManga.copy(
            id = "manga-completed",
            title = "Completed Manga",
            normalizedDomain = "completed.example",
            seriesUrl = "https://completed.example/series",
            entryChapterUrl = "https://completed.example/chapter/1",
        )
        val readingManga = testManga.copy(
            id = "manga-reading",
            title = "Reading Manga",
            normalizedDomain = "reading.example",
            seriesUrl = "https://reading.example/series",
            entryChapterUrl = "https://reading.example/chapter/1",
        )
        repository.saveManga(testManga)
        repository.saveManga(completedManga)
        repository.saveManga(readingManga)
        repository.updateMangaTrackingState(testManga.id, MangaStatus.PAUSED, false)
        repository.updateMangaTrackingState(completedManga.id, MangaStatus.COMPLETED, false)
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = testManga.id,
                isEnabled = false,
                lastAttemptAtEpochMillis = 80L,
                lastSuccessAtEpochMillis = 70L,
                lastOutcome = "FAILURE",
            ),
        )
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = readingManga.id,
                isEnabled = false,
                lastAttemptAtEpochMillis = 60L,
                lastSuccessAtEpochMillis = 50L,
                lastOutcome = "SUCCESS",
            ),
        )

        val result = repository.reactivateMonitoringForPausedOrCompleted()
        val secondResult = repository.reactivateMonitoringForPausedOrCompleted()

        assertEquals(setOf(testManga.id, completedManga.id), result.mangaIdsToSchedule)
        assertEquals(2, result.reactivatedCount)
        assertEquals(0, secondResult.reactivatedCount)
        assertTrue(repository.observeMonitoringSettings(testManga.id).first()?.isEnabled == true)
        assertEquals(
            80L,
            repository.observeMonitoringSettings(testManga.id).first()
                ?.lastAttemptAtEpochMillis,
        )
        assertTrue(repository.observeMonitoringSettings(completedManga.id).first()?.isEnabled == true)
        assertFalse(repository.observeMonitoringSettings(readingManga.id).first()?.isEnabled == true)
    }

    @Test
    fun bulkTrackingUpdatesPreserveUnchangedFieldsAndMonitoring() = runBlocking {
        val secondManga = testManga.copy(
            id = "manga-two",
            title = "Manga Two",
            normalizedDomain = "other.example",
            seriesUrl = "https://other.example/series",
            entryChapterUrl = "https://other.example/chapter/1",
        )
        repository.saveManga(testManga)
        repository.saveManga(secondManga)
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = testManga.id,
                isEnabled = true,
                lastAttemptAtEpochMillis = 80L,
                lastSuccessAtEpochMillis = 70L,
                lastOutcome = "SUCCESS",
            ),
        )
        repository.saveMonitoringSettings(
            MonitoringSettings(
                mangaId = secondManga.id,
                isEnabled = true,
                lastAttemptAtEpochMillis = 60L,
                lastSuccessAtEpochMillis = 50L,
                lastOutcome = "SUCCESS",
            ),
        )

        assertEquals(
            2,
            repository.updateMangaTrackingStates(
                mangaIds = setOf(testManga.id, secondManga.id),
                status = MangaStatus.PAUSED,
            ),
        )
        assertEquals(
            2,
            repository.updateMangaTrackingStates(
                mangaIds = setOf(testManga.id, secondManga.id),
                isFavorite = true,
            ),
        )

        listOf(testManga.id, secondManga.id).forEach { mangaId ->
            val manga = repository.observeManga(mangaId).first()
            val settings = repository.observeMonitoringSettings(mangaId).first()
            assertEquals(MangaStatus.PAUSED, manga?.status)
            assertTrue(manga?.isFavorite == true)
            assertTrue(settings?.isEnabled == true)
        }
        assertEquals(0, repository.updateMangaTrackingStates(emptySet(), status = MangaStatus.READING))
    }

    @Test
    fun chaptersAndMonitoringSettingsRequireAnExistingManga() {
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                database.chapterDao().insertIfMissing(
                    ChapterEntity(
                        id = "orphan-chapter",
                        mangaId = "missing-manga",
                        sourceChapterKey = "chapter-1",
                        label = "Chapter 1",
                        chapterKind = "NUMBERED",
                        normalizedNumber = "1",
                        url = "https://example.test/1",
                        publishedAtEpochMillis = null,
                        firstDetectedAtEpochMillis = 1L,
                        notificationPostedAtEpochMillis = null,
                    ),
                )
            }
        }
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                database.monitoringSettingsDao().upsert(
                    MonitoringSettingsEntity(
                        mangaId = "missing-manga",
                        isEnabled = true,
                        lastAttemptAtEpochMillis = null,
                        lastSuccessAtEpochMillis = null,
                        lastOutcome = null,
                    ),
                )
            }
        }
    }

    @Test
    fun recentlyFoundChaptersExcludeImportedBaselineAndIncludeSuccessfulCheckNumbers() = runBlocking {
        repository.saveManga(testManga)
        repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-1")),
            detectedAtEpochMillis = 20L,
        )

        assertTrue(repository.observeRecentlyFoundChapters(0L).first().isEmpty())

        val newChapterId = repository.recordSuccessfulCheck(
            mangaId = testManga.id,
            snapshot = completeSnapshot(
                testChapter("chapter-1"),
                numberedChapter("chapter-2", "2", "https://example.test/2"),
            ),
            attempt = CheckAttempt(
                id = "recent-success",
                mangaId = testManga.id,
                trigger = "AUTOMATIC",
                startedAtEpochMillis = 30L,
                finishedAtEpochMillis = 40L,
                outcome = "SUCCESS",
                errorCode = null,
            ),
        ).newChapterIds.single()

        val recentChapters = repository.observeRecentlyFoundChapters(0L).first()
        assertEquals(listOf(newChapterId), recentChapters.map { it.chapterId })
        assertEquals("NUMBERED", recentChapters.single().chapterKind)
        assertEquals("2", recentChapters.single().normalizedNumber)
    }

    @Test
    fun incompleteParserResultCannotBePersistedAsAnEmptySnapshot() {
        assertThrows(IllegalArgumentException::class.java) {
            ValidatedChapterSnapshot.fromParserSuccess(
                chapters = emptyList(),
                isComplete = false,
            )
        }
    }

    @Test
    fun successfulEmptySnapshotDoesNotDeletePreviouslyStoredChapters() = runBlocking {
        repository.saveManga(testManga)
        repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        )

        val result = repository.saveFoundChapters(
            mangaId = testManga.id,
            snapshot = completeSnapshot(),
            detectedAtEpochMillis = 20L,
        )

        assertTrue(result.newChapterIds.isEmpty())
        assertEquals(1, repository.observeChapters(testManga.id).first().size)
    }

    @Test
    fun registeringMangaAtomicallySeedsChaptersAndDuplicateSeriesKeepsReadingState() = runBlocking {
        val firstRegistration = repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-1")),
            detectedAtEpochMillis = 10L,
        )

        assertEquals(MangaRegistrationResult.Added(testManga.id, 1), firstRegistration)
        val firstChapter = repository.observeChapters(testManga.id).first().single()
        repository.setChapterReadState(
            chapterId = firstChapter.id,
            action = ReadingAction.READ,
            origin = ReadingActionOrigin.DETAIL_SCREEN,
            occurredAtEpochMillis = 15L,
        )

        val duplicateRegistration = repository.registerManga(
            manga = testManga.copy(
                id = "duplicate-manga",
                title = "A title that must not replace the saved one",
                entryChapterUrl = "https://example.test/chapter/2",
            ),
            initialChapters = listOf(
                testChapter("chapter-1").copy(url = "https://example.test/chapter/1-updated"),
                testChapter("chapter-2"),
            ),
            detectedAtEpochMillis = 20L,
        )

        assertEquals(MangaRegistrationResult.AlreadyTracked(testManga.id), duplicateRegistration)
        val libraryManga = repository.observeLibrary().first().single()
        assertEquals("Test manga", libraryManga.title)
        assertEquals("Chapter 2", libraryManga.latestChapterLabel)
        assertEquals(20L, libraryManga.latestChapterAtEpochMillis)
        assertEquals(1, libraryManga.unreadChapterCount)
        assertTrue(libraryManga.monitoringEnabled)
        val chapters = repository.observeChapters(testManga.id).first()
        assertEquals(2, chapters.size)
        assertTrue(chapters.single { it.sourceChapterKey == "chapter-1" }.isRead)
        assertFalse(chapters.single { it.sourceChapterKey == "chapter-2" }.isRead)
    }

    @Test
    fun registeringRecentWindowBaselinesPersistsSelectedChaptersUnreadWithoutNotifications() = runBlocking {
        data class RegistrationScenario(
            val name: String,
            val entryChapterKey: String,
            val initialChapters: List<DiscoveredChapter>,
            val expectedChapterKeys: Set<String>,
        )

        val scenarios = listOf(
            RegistrationScenario(
                name = "latest",
                entryChapterKey = "chapter-10",
                initialChapters = listOf(testChapter("chapter-10")),
                expectedChapterKeys = setOf("chapter-10"),
            ),
            RegistrationScenario(
                name = "middle",
                entryChapterKey = "chapter-9",
                initialChapters = listOf(testChapter("chapter-10"), testChapter("chapter-9")),
                expectedChapterKeys = setOf("chapter-10", "chapter-9"),
            ),
            RegistrationScenario(
                name = "outside-fallback",
                entryChapterKey = "chapter-10",
                initialChapters = listOf(testChapter("chapter-10")),
                expectedChapterKeys = setOf("chapter-10"),
            ),
        )

        scenarios.forEach { scenario ->
            val host = "${scenario.name}.example.test"
            val initialChapters = scenario.initialChapters.map { chapter ->
                chapter.copy(url = "https://$host/${chapter.normalizedNumber}")
            }
            val manga = testManga.copy(
                id = "manga-${scenario.name}",
                title = "Test manga ${scenario.name}",
                seriesUrl = "https://$host/series",
                entryChapterUrl = initialChapters
                    .single { it.sourceChapterKey == scenario.entryChapterKey }
                    .url,
                normalizedDomain = host,
            )
            val result = repository.registerManga(
                manga = manga,
                initialChapters = initialChapters,
                detectedAtEpochMillis = 10L,
            )

            assertEquals(
                MangaRegistrationResult.Added(manga.id, initialChapters.size),
                result,
            )
            val savedChapters = repository.observeChapters(manga.id).first()
            assertEquals(
                scenario.expectedChapterKeys,
                savedChapters.map { it.sourceChapterKey }.toSet(),
            )
            assertTrue(savedChapters.all { !it.isRead })
            assertTrue(repository.getPendingChapterNotifications(manga.id).isEmpty())
            assertEquals(manga.entryChapterUrl, repository.observeManga(manga.id).first()?.entryChapterUrl)
        }
    }

    @Test
    fun registeringFromAnIncompleteSiteCanSeedItsKnownCurrentChapter() = runBlocking {
        val result = repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-426")),
            detectedAtEpochMillis = 10L,
        )

        assertEquals(MangaRegistrationResult.Added(testManga.id, 1), result)
        val chapter = repository.observeChapters(testManga.id).first().single()
        assertEquals("chapter-426", chapter.sourceChapterKey)
        assertFalse(chapter.isRead)
        assertTrue(repository.observeLibrary().first().single().monitoringEnabled)
    }

    @Test
    fun registeringWithUnsupportedAutomaticUpdatesKeepsMonitoringPaused() = runBlocking {
        val result = repository.registerManga(
            manga = testManga,
            initialChapters = listOf(testChapter("chapter-185")),
            detectedAtEpochMillis = 10L,
            monitoringEnabled = false,
        )

        assertEquals(MangaRegistrationResult.Added(testManga.id, 1), result)
        assertFalse(repository.observeLibrary().first().single().monitoringEnabled)
        assertFalse(repository.observeMonitoringSettings(testManga.id).first()?.isEnabled == true)
        assertEquals(1, repository.observeChapters(testManga.id).first().size)
    }

    private fun openDatabase(): MangaTrackerDatabase =
        Room.databaseBuilder(
            context,
            MangaTrackerDatabase::class.java,
            databaseName,
        ).addMigrations(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
        )
            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        seedSecretSources(db)
                    }
                },
            )
            .allowMainThreadQueries()
            .build()

    private fun newRepository() =
        RoomMangaRepository(database) {
            nextId += 1
            "new-chapter-$nextId"
        }

    private fun checkAttempt(
        id: String,
        startedAt: Long,
        finishedAt: Long,
        outcome: String,
        errorCode: String?,
        mangaId: String = testManga.id,
    ) = CheckAttempt(
        id = id,
        mangaId = mangaId,
        trigger = "AUTOMATIC",
        startedAtEpochMillis = startedAt,
        finishedAtEpochMillis = finishedAt,
        outcome = outcome,
        errorCode = errorCode,
    )

    private fun repositoryAfterMigration() = RoomMangaRepository(database)

    private fun createVersionOneDatabase() {
        val file = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            legacy.execSQL(
                """
                CREATE TABLE manga (
                    id TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    originalCoverUrl TEXT,
                    seriesUrl TEXT,
                    entryChapterUrl TEXT NOT NULL,
                    normalizedDomain TEXT NOT NULL,
                    createdAtEpochMillis INTEGER NOT NULL,
                    updatedAtEpochMillis INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "CREATE UNIQUE INDEX index_manga_normalizedDomain_seriesUrl " +
                    "ON manga (normalizedDomain, seriesUrl)",
            )
            legacy.execSQL(
                """
                CREATE TABLE chapter (
                    id TEXT NOT NULL PRIMARY KEY,
                    mangaId TEXT NOT NULL,
                    sourceChapterKey TEXT NOT NULL,
                    label TEXT NOT NULL,
                    chapterKind TEXT NOT NULL,
                    normalizedNumber TEXT,
                    url TEXT NOT NULL,
                    publishedAtEpochMillis INTEGER,
                    firstDetectedAtEpochMillis INTEGER NOT NULL,
                    notificationPostedAtEpochMillis INTEGER,
                    FOREIGN KEY(mangaId) REFERENCES manga(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "CREATE UNIQUE INDEX index_chapter_mangaId_sourceChapterKey " +
                    "ON chapter (mangaId, sourceChapterKey)",
            )
            legacy.execSQL(
                """
                CREATE TABLE reading_state (
                    chapterId TEXT NOT NULL PRIMARY KEY,
                    isRead INTEGER NOT NULL,
                    changedAtEpochMillis INTEGER NOT NULL,
                    FOREIGN KEY(chapterId) REFERENCES chapter(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "CREATE INDEX index_reading_state_chapterId ON reading_state (chapterId)",
            )
            legacy.execSQL(
                """
                CREATE TABLE reading_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    chapterId TEXT NOT NULL,
                    action TEXT NOT NULL,
                    origin TEXT NOT NULL,
                    occurredAtEpochMillis INTEGER NOT NULL,
                    FOREIGN KEY(chapterId) REFERENCES chapter(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "CREATE INDEX index_reading_history_chapterId_occurredAtEpochMillis " +
                    "ON reading_history (chapterId, occurredAtEpochMillis)",
            )
            legacy.execSQL(
                """
                CREATE TABLE domain_parser_config (
                    normalizedHost TEXT NOT NULL PRIMARY KEY,
                    parserId TEXT NOT NULL,
                    formatVersion INTEGER NOT NULL,
                    configJson TEXT NOT NULL,
                    updatedAtEpochMillis INTEGER NOT NULL,
                    validatedAtEpochMillis INTEGER
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                """
                CREATE TABLE monitoring_state (
                    mangaId TEXT NOT NULL PRIMARY KEY,
                    isEnabled INTEGER NOT NULL,
                    lastAttemptAtEpochMillis INTEGER,
                    lastSuccessAtEpochMillis INTEGER,
                    lastOutcome TEXT,
                    FOREIGN KEY(mangaId) REFERENCES manga(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                """
                CREATE TABLE check_attempt (
                    id TEXT NOT NULL PRIMARY KEY,
                    mangaId TEXT NOT NULL,
                    trigger TEXT NOT NULL,
                    startedAtEpochMillis INTEGER NOT NULL,
                    finishedAtEpochMillis INTEGER,
                    outcome TEXT NOT NULL,
                    errorCode TEXT,
                    FOREIGN KEY(mangaId) REFERENCES manga(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "CREATE INDEX index_check_attempt_mangaId_startedAtEpochMillis " +
                    "ON check_attempt (mangaId, startedAtEpochMillis)",
            )
            legacy.execSQL(
                """
                INSERT INTO manga VALUES (
                    'legacy-manga', 'Legacy manga', NULL, 'https://example.test/series',
                    'https://example.test/chapter/1', 'example.test', 1, 2
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                """
                INSERT INTO chapter VALUES (
                    'legacy-chapter', 'legacy-manga', 'chapter-1', 'Chapter 1',
                    'NUMBERED', '1', 'https://example.test/chapter/1', NULL, 3, NULL
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "INSERT INTO reading_state VALUES ('legacy-chapter', 1, 4)",
            )
            legacy.execSQL(
                "INSERT INTO reading_history VALUES (1, 'legacy-chapter', 'READ', 'DETAIL_SCREEN', 4)",
            )
            legacy.execSQL(
                """
                INSERT INTO domain_parser_config VALUES (
                    'example.test', 'manual-css', 2, '{"chapter":"a.chapter"}', 5, 4
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "INSERT INTO monitoring_state VALUES ('legacy-manga', 1, 6, 5, 'SUCCESS')",
            )
            legacy.execSQL(
                "INSERT INTO check_attempt VALUES ('legacy-attempt', 'legacy-manga', 'MANUAL', 6, 7, 'SUCCESS', NULL)",
            )
            legacy.execSQL(
                "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)",
            )
            legacy.execSQL(
                """
                INSERT INTO room_master_table (id, identity_hash)
                VALUES (42, '3e7953fe75e6966b9e871c0bbd4172ff')
                """.trimIndent(),
            )
            legacy.version = 1
        } finally {
            legacy.close()
        }
    }

    private fun testChapter(sourceChapterKey: String) =
        DiscoveredChapter(
            sourceChapterKey = sourceChapterKey,
            label = "Chapter ${sourceChapterKey.substringAfterLast('-')}",
            chapterKind = "NUMBERED",
            normalizedNumber = sourceChapterKey.substringAfterLast('-'),
            url = "https://example.test/${sourceChapterKey.substringAfterLast('-')}",
            publishedAtEpochMillis = null,
        )

    private fun numberedChapter(sourceKey: String, number: String, url: String) =
        DiscoveredChapter(
            sourceChapterKey = sourceKey,
            label = "Chapter $number",
            chapterKind = "NUMBERED",
            normalizedNumber = number,
            url = url,
            publishedAtEpochMillis = null,
        )

    private fun completeSnapshot(vararg chapters: DiscoveredChapter) =
        ValidatedChapterSnapshot.fromParserSuccess(
            chapters = chapters.toList(),
            isComplete = true,
        )

    private fun backupChapter(id: String, detectedAtEpochMillis: Long) =
        TrackedChapter(
            id = id,
            mangaId = testManga.id,
            sourceChapterKey = id,
            label = "Chapter $id",
            chapterKind = "NUMBERED",
            normalizedNumber = id,
            url = "https://example.test/$id",
            publishedAtEpochMillis = null,
            firstDetectedAtEpochMillis = detectedAtEpochMillis,
            notificationPostedAtEpochMillis = null,
            isRead = false,
        )

    private val testManga =
        Manga(
            id = "manga-1",
            title = "Test manga",
            originalCoverUrl = null,
            seriesUrl = "https://example.test/series",
            entryChapterUrl = "https://example.test/chapter/1",
            normalizedDomain = "example.test",
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 2L,
        )
}

private class FileDatabaseContext(
    base: Context,
    private val databaseDirectory: File,
) : ContextWrapper(base) {
    override fun getApplicationContext(): Context = this

    override fun getDatabasePath(name: String): File = File(databaseDirectory, name)

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?,
    ): SQLiteDatabase {
        val file = getDatabasePath(name)
        file.parentFile?.mkdirs()
        return SQLiteDatabase.openOrCreateDatabase(file, factory)
    }

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?,
        errorHandler: DatabaseErrorHandler?,
    ): SQLiteDatabase {
        val file = getDatabasePath(name)
        file.parentFile?.mkdirs()
        return SQLiteDatabase.openDatabase(
            file.absolutePath,
            factory,
            SQLiteDatabase.CREATE_IF_NECESSARY,
            errorHandler,
        )
    }
}
