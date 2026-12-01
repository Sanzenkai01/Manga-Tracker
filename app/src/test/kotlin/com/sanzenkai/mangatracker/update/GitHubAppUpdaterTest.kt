package com.sanzenkai.mangatracker.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubAppUpdaterTest {
    @Test
    fun comparesSemanticVersions() {
        assertTrue(GitHubAppUpdater.compareVersions("0.2.0", "0.1.9") > 0)
        assertEquals(0, GitHubAppUpdater.compareVersions("1.0", "1.0.0"))
        assertTrue(GitHubAppUpdater.compareVersions("0.1.0", "0.2.0") < 0)
    }

    @Test
    fun parsesReleaseWithVerifiedApkAsset() {
        val json = """
            {
              "tag_name": "v0.2.0",
              "body": "Bug fixes",
              "published_at": "2026-12-01T12:00:00Z",
              "assets": [
                {
                  "name": "manga-tracker.apk",
                  "browser_download_url": "https://github.com/Sanzenkai01/Manga-Tracker/releases/download/v0.2.0/manga-tracker.apk"
                },
                {
                  "name": "manga-tracker.apk.sha256",
                  "browser_download_url": "https://github.com/Sanzenkai01/Manga-Tracker/releases/download/v0.2.0/manga-tracker.apk.sha256"
                }
              ]
            }
        """.trimIndent()

        val result = GitHubAppUpdater.parseLatestRelease(json, "0.1.0")

        assertTrue(result is AppUpdateCheckResult.Available)
        val update = (result as AppUpdateCheckResult.Available).update
        assertEquals("0.2.0", update.versionName)
        assertEquals("Bug fixes", update.notes)
        assertTrue(update.apkUrl.endsWith("manga-tracker.apk"))
        assertTrue(update.checksumUrl.endsWith("manga-tracker.apk.sha256"))
    }

    @Test
    fun rejectsReleaseWithoutApkChecksum() {
        val json = """
            {
              "tag_name": "v0.2.0",
              "assets": [
                {
                  "name": "manga-tracker.apk",
                  "browser_download_url": "https://github.com/Sanzenkai01/Manga-Tracker/releases/download/v0.2.0/manga-tracker.apk"
                }
              ]
            }
        """.trimIndent()

        assertEquals(
            null,
            GitHubAppUpdater.parseLatestRelease(json, "0.1.0"),
        )
    }
}
