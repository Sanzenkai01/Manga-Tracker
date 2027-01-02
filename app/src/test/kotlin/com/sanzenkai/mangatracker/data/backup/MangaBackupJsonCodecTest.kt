package com.sanzenkai.mangatracker.data.backup

import android.app.Application
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupEntry
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupSnapshot
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.ReadingAction
import com.sanzenkai.mangatracker.core.domain.model.ReadingHistoryEntry
import com.sanzenkai.mangatracker.core.domain.model.SiteConfiguration
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class MangaBackupJsonCodecTest {
    @Test
    fun encryptedBackupPayloadRoundTripsSecretScopeAndMutedReleases() {
        val normalSnapshot = backupWithForecastChapter()
        val secretSnapshot = normalSnapshot.copy(
            mangas = normalSnapshot.mangas.map { entry ->
                entry.copy(
                    manga = entry.manga.copy(isSecret = true, secretSiteKey = "bakai"),
                    chapters = entry.chapters.map { it.copy(isMuted = true) },
                )
            },
        )

        assertEquals(
            secretSnapshot,
            MangaBackupJsonCodec.decode(MangaBackupJsonCodec.encode(secretSnapshot)),
        )
    }

    @Test
    fun encodedBackupIncludesLibraryProgressAndSavedConfiguration() {
        val backup = MangaBackupSnapshot(
            exportedAtEpochMillis = 100L,
            libraryLayout = LibraryLayout.GRID,
            mangas = listOf(
                MangaBackupEntry(
                    manga = Manga(
                        id = "manga-1",
                        title = "A manga",
                        originalCoverUrl = null,
                        seriesUrl = "https://example.test/series",
                        entryChapterUrl = "https://example.test/chapter/1",
                        normalizedDomain = "example.test",
                        createdAtEpochMillis = 1L,
                        updatedAtEpochMillis = 2L,
                        status = MangaStatus.PAUSED,
                        isFavorite = true,
                        rating = 4,
                    ),
                    chapters = listOf(
                        TrackedChapter(
                            id = "chapter-1",
                            mangaId = "manga-1",
                            sourceChapterKey = "chapter-1",
                            label = "Chapter 1",
                            chapterKind = "NUMBERED",
                            normalizedNumber = "1",
                            url = "https://example.test/chapter/1",
                            publishedAtEpochMillis = null,
                            firstDetectedAtEpochMillis = 10L,
                            notificationPostedAtEpochMillis = null,
                            isRead = true,
                            isForecastEligible = true,
                            previewImageUrl = "https://cdn.example.test/previews/chapter-1.jpg",
                        ),
                    ),
                    readingHistory = listOf(
                        ReadingHistoryEntry(
                            id = 5L,
                            chapterId = "chapter-1",
                            action = ReadingAction.READ,
                            origin = "DETAIL_SCREEN",
                            occurredAtEpochMillis = 20L,
                        ),
                    ),
                    monitoringSettings = MonitoringSettings(
                        mangaId = "manga-1",
                        isEnabled = true,
                        lastAttemptAtEpochMillis = 30L,
                        lastSuccessAtEpochMillis = 30L,
                        lastOutcome = "SUCCESS",
                    ),
                    checkAttempts = listOf(
                        CheckAttempt(
                            id = "attempt-1",
                            mangaId = "manga-1",
                            trigger = "MANUAL",
                            startedAtEpochMillis = 30L,
                            finishedAtEpochMillis = 30L,
                            outcome = "SUCCESS",
                            errorCode = null,
                        ),
                    ),
                ),
            ),
            siteConfigurations = listOf(
                SiteConfiguration(
                    normalizedHost = "example.test",
                    parserId = "manual-css",
                    formatVersion = 2,
                    configJson = """{"chapter":"a.chapter"}""",
                    updatedAtEpochMillis = 40L,
                    validatedAtEpochMillis = null,
                ),
            ),
        )

        val encoded = MangaBackupJsonCodec.encode(backup)
        assertEquals(backup, MangaBackupJsonCodec.decode(encoded))

        val json = JSONObject(encoded)
        val mangaEntry = json.getJSONArray("mangas").getJSONObject(0)
        val chapter = mangaEntry.getJSONArray("chapters").getJSONObject(0)
        val configuration = json.getJSONArray("siteConfigurations").getJSONObject(0)

        assertEquals(MangaBackupSnapshot.CURRENT_FORMAT_VERSION, json.getInt("formatVersion"))
        assertEquals(100L, json.getLong("exportedAtEpochMillis"))
        assertEquals("GRID", json.getString("libraryLayout"))
        assertTrue(mangaEntry.getJSONObject("manga").isNull("originalCoverUrl"))
        assertEquals(4, mangaEntry.getJSONObject("manga").getInt("rating"))
        assertTrue(chapter.getBoolean("isRead"))
        assertTrue(chapter.getBoolean("isForecastEligible"))
        assertEquals(
            "https://cdn.example.test/previews/chapter-1.jpg",
            chapter.getString("previewImageUrl"),
        )
        assertEquals("READ", mangaEntry.getJSONArray("readingHistory").getJSONObject(0).getString("action"))
        assertTrue(mangaEntry.getJSONObject("monitoringSettings").getBoolean("isEnabled"))
        assertEquals("manual-css", configuration.getString("parserId"))
        assertTrue(configuration.isNull("validatedAtEpochMillis"))

        val unsafeUrlBackup = backup.copy(
            mangas = backup.mangas.map { entry ->
                entry.copy(
                    manga = entry.manga.copy(entryChapterUrl = "file:///private/backup.json"),
                )
            },
        )
        assertThrows(IllegalArgumentException::class.java) {
            MangaBackupJsonCodec.decode(MangaBackupJsonCodec.encode(unsafeUrlBackup))
        }
    }

    @Test
    fun decodeAcceptsBackupsCreatedBeforeChapterPreviewsWereAdded() {
        val encoded = MangaBackupJsonCodec.encode(backupWithForecastChapter())
        val json = JSONObject(encoded)
        json.getJSONArray("mangas")
            .getJSONObject(0)
            .getJSONArray("chapters")
            .getJSONObject(0)
            .remove("previewImageUrl")

        val restored = MangaBackupJsonCodec.decode(json.toString())

        assertNull(restored.mangas.single().chapters.single().previewImageUrl)
    }

    @Test
    fun decodeRejectsChapterReferencesThatDoNotBelongToTheirManga() {
        val backup = MangaBackupSnapshot(
            exportedAtEpochMillis = 100L,
            mangas = listOf(
                MangaBackupEntry(
                    manga = Manga(
                        id = "manga-1",
                        title = "A manga",
                        originalCoverUrl = null,
                        seriesUrl = "https://example.test/series",
                        entryChapterUrl = "https://example.test/chapter/1",
                        normalizedDomain = "example.test",
                        createdAtEpochMillis = 1L,
                        updatedAtEpochMillis = 2L,
                    ),
                    chapters = listOf(
                        TrackedChapter(
                            id = "chapter-1",
                            mangaId = "other-manga",
                            sourceChapterKey = "chapter-1",
                            label = "Chapter 1",
                            chapterKind = "NUMBERED",
                            normalizedNumber = "1",
                            url = "https://example.test/chapter/1",
                            publishedAtEpochMillis = null,
                            firstDetectedAtEpochMillis = 10L,
                            notificationPostedAtEpochMillis = null,
                            isRead = false,
                        ),
                    ),
                    readingHistory = emptyList(),
                    monitoringSettings = null,
                    checkAttempts = emptyList(),
                ),
            ),
            siteConfigurations = emptyList(),
        )

        assertThrows(IllegalArgumentException::class.java) {
            MangaBackupJsonCodec.decode(MangaBackupJsonCodec.encode(backup))
        }
    }

    @Test
    fun decodeAcceptsLegacyVersionOneAndDefaultsToListLayout() {
        val json = JSONObject()
            .put("format", "com.sanzenkai.mangatracker.backup")
            .put("formatVersion", 1)
            .put("exportedAtEpochMillis", 100L)
            .put("mangas", JSONArray())
            .put("siteConfigurations", JSONArray())

        val snapshot = MangaBackupJsonCodec.decode(json.toString())

        assertEquals(LibraryLayout.LIST, snapshot.libraryLayout)
        assertEquals(MangaBackupSnapshot.CURRENT_FORMAT_VERSION, snapshot.formatVersion)
    }

    @Test
    fun decodeVersionTwoDefaultsTrackingFieldsForExistingBackups() {
        val backup = MangaBackupSnapshot(
            exportedAtEpochMillis = 100L,
            mangas = listOf(
                MangaBackupEntry(
                    manga = Manga(
                        id = "manga-1",
                        title = "A manga",
                        originalCoverUrl = null,
                        seriesUrl = "https://example.test/series",
                        entryChapterUrl = "https://example.test/chapter/1",
                        normalizedDomain = "example.test",
                        createdAtEpochMillis = 1L,
                        updatedAtEpochMillis = 2L,
                    ),
                    chapters = emptyList(),
                    readingHistory = emptyList(),
                    monitoringSettings = null,
                    checkAttempts = emptyList(),
                ),
            ),
            siteConfigurations = emptyList(),
        )
        val legacyJson = JSONObject(MangaBackupJsonCodec.encode(backup))
            .put("formatVersion", 2)
        legacyJson.getJSONArray("mangas")
            .getJSONObject(0)
            .getJSONObject("manga")
            .apply {
                remove("status")
                remove("isFavorite")
            }

        val restored = MangaBackupJsonCodec.decode(legacyJson.toString()).mangas.single().manga

        assertEquals(MangaStatus.READING, restored.status)
        assertEquals(false, restored.isFavorite)
        assertEquals(null, restored.rating)
    }

    @Test
    fun decodeLegacyVersionThreeDefaultsChapterForecastEligibilityToFalse() {
        val legacyJson = JSONObject(
            MangaBackupJsonCodec.encode(backupWithForecastChapter()),
        ).put("formatVersion", 3)
        legacyJson.getJSONArray("mangas")
            .getJSONObject(0)
            .getJSONArray("chapters")
            .getJSONObject(0)
            .remove("isForecastEligible")

        val chapter = MangaBackupJsonCodec.decode(legacyJson.toString())
            .mangas.single().chapters.single()

        assertEquals(false, chapter.isForecastEligible)
    }

    @Test
    fun decodeRejectsUnsupportedBackupVersions() {
        val json = JSONObject()
            .put("format", "com.sanzenkai.mangatracker.backup")
            .put("formatVersion", MangaBackupSnapshot.CURRENT_FORMAT_VERSION + 1)
            .put("exportedAtEpochMillis", 100L)
            .put("mangas", JSONArray())
            .put("siteConfigurations", JSONArray())

        assertThrows(IllegalArgumentException::class.java) {
            MangaBackupJsonCodec.decode(json.toString())
        }
    }

    @Test
    fun encodedBackupRetainsRecentAttemptsAndMonitoringSignals() {
        val attempts = buildList {
            repeat(160) { index ->
                add(checkAttempt("old-success-$index", index.toLong(), "SUCCESS"))
            }
            add(checkAttempt("latest-success", 161L, "SUCCESS"))
            repeat(5) { index ->
                add(checkAttempt("site-failure-$index", 162L + index, "FAILURE", "PAGE_UNAVAILABLE"))
            }
            repeat(110) { index ->
                add(checkAttempt("network-failure-$index", 167L + index, "FAILURE", "NETWORK_ERROR"))
            }
        }

        val encoded = MangaBackupJsonCodec.encode(backupWithCheckAttempts(attempts))
        val retained = MangaBackupJsonCodec.decode(encoded).mangas.single().checkAttempts

        assertEquals(106, retained.size)
        assertTrue(retained.any { it.id == "latest-success" })
        assertTrue(retained.any { it.id == "site-failure-0" })
        assertTrue(retained.none { it.id == "old-success-0" })
        assertEquals(5, retained.count { it.errorCode == "PAGE_UNAVAILABLE" })
    }

    private fun backupWithCheckAttempts(attempts: List<CheckAttempt>) = MangaBackupSnapshot(
        exportedAtEpochMillis = 300L,
        mangas = listOf(
            MangaBackupEntry(
                manga = Manga(
                    id = "manga-1",
                    title = "A manga",
                    originalCoverUrl = null,
                    seriesUrl = "https://example.test/series",
                    entryChapterUrl = "https://example.test/chapter/1",
                    normalizedDomain = "example.test",
                    createdAtEpochMillis = 1L,
                    updatedAtEpochMillis = 2L,
                ),
                chapters = emptyList(),
                readingHistory = emptyList(),
                monitoringSettings = null,
                checkAttempts = attempts,
            ),
        ),
        siteConfigurations = emptyList(),
    )

    private fun backupWithForecastChapter() = MangaBackupSnapshot(
        exportedAtEpochMillis = 100L,
        mangas = listOf(
            MangaBackupEntry(
                manga = Manga(
                    id = "manga-1",
                    title = "A manga",
                    originalCoverUrl = null,
                    seriesUrl = "https://example.test/series",
                    entryChapterUrl = "https://example.test/chapter/1",
                    normalizedDomain = "example.test",
                    createdAtEpochMillis = 1L,
                    updatedAtEpochMillis = 2L,
                ),
                chapters = listOf(
                    TrackedChapter(
                        id = "chapter-1",
                        mangaId = "manga-1",
                        sourceChapterKey = "chapter-1",
                        label = "Chapter 1",
                        chapterKind = "NUMBERED",
                        normalizedNumber = "1",
                        url = "https://example.test/chapter/1",
                        publishedAtEpochMillis = null,
                        firstDetectedAtEpochMillis = 10L,
                        notificationPostedAtEpochMillis = null,
                        isRead = false,
                    ),
                ),
                readingHistory = emptyList(),
                monitoringSettings = null,
                checkAttempts = emptyList(),
            ),
        ),
        siteConfigurations = emptyList(),
    )

    private fun checkAttempt(
        id: String,
        startedAt: Long,
        outcome: String,
        errorCode: String? = null,
    ) = CheckAttempt(
        id = id,
        mangaId = "manga-1",
        trigger = "AUTOMATIC",
        startedAtEpochMillis = startedAt,
        finishedAtEpochMillis = startedAt + 1L,
        outcome = outcome,
        errorCode = errorCode,
    )
}
