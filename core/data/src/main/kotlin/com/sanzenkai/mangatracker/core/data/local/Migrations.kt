package com.sanzenkai.mangatracker.core.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sanzenkai.mangatracker.core.domain.model.DemonicEvolutionChapterNumber
import com.sanzenkai.mangatracker.core.domain.model.normalizeChapterLabel
import com.sanzenkai.mangatracker.core.localization.localizedMessage

private data class ChapterLabelMigrationRow(
    val id: String,
    val label: String,
    val normalizedNumber: String?,
    val url: String,
    val normalizedDomain: String,
)

val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `domain_parser_config` RENAME TO `site_configuration`")
            db.execSQL("ALTER TABLE `monitoring_state` RENAME TO `monitoring_settings`")
            db.execSQL(
                """
                CREATE INDEX IF NOT EXISTS
                `index_chapter_mangaId_firstDetectedAtEpochMillis`
                ON `chapter` (`mangaId`, `firstDetectedAtEpochMillis`)
                """.trimIndent(),
            )
        }
    }

val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `pending_chapter_notification` (
                    `chapterId` TEXT NOT NULL,
                    PRIMARY KEY(`chapterId`),
                    FOREIGN KEY(`chapterId`) REFERENCES `chapter`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
        }
    }

val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `manga` ADD COLUMN `customCoverUri` TEXT")
        }
    }

val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `manga` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'READING'",
            )
            db.execSQL(
                "ALTER TABLE `manga` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0",
            )
        }
    }

val MIGRATION_5_6 =
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val chapters = mutableListOf<ChapterLabelMigrationRow>()
            db.query(
                """
                SELECT chapter.id, chapter.label, chapter.normalizedNumber, chapter.url,
                       manga.normalizedDomain
                FROM chapter
                INNER JOIN manga ON manga.id = chapter.mangaId
                """.trimIndent(),
            ).use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow("id")
                val labelIndex = cursor.getColumnIndexOrThrow("label")
                val numberIndex = cursor.getColumnIndexOrThrow("normalizedNumber")
                val urlIndex = cursor.getColumnIndexOrThrow("url")
                val domainIndex = cursor.getColumnIndexOrThrow("normalizedDomain")
                while (cursor.moveToNext()) {
                    chapters += ChapterLabelMigrationRow(
                        id = cursor.getString(idIndex),
                        label = cursor.getString(labelIndex),
                        normalizedNumber = if (cursor.isNull(numberIndex)) {
                            null
                        } else {
                            cursor.getString(numberIndex)
                        },
                        url = cursor.getString(urlIndex),
                        normalizedDomain = cursor.getString(domainIndex),
                    )
                }
            }
            chapters.forEach { chapter ->
                val demonicNumber = if (
                    DemonicEvolutionChapterNumber.isSupportedHost(chapter.normalizedDomain)
                ) {
                    DemonicEvolutionChapterNumber.fromUrl(chapter.url)
                } else {
                    null
                }
                val normalizedNumber = demonicNumber ?: chapter.normalizedNumber
                val normalizedLabel = demonicNumber?.let { number ->
                    localizedMessage("Chapter $number", "Capítulo $number")
                } ?: normalizeChapterLabel(chapter.label, normalizedNumber)
                if (
                    normalizedLabel != chapter.label ||
                    normalizedNumber != chapter.normalizedNumber
                ) {
                    db.execSQL(
                        "UPDATE `chapter` SET `label` = ?, `normalizedNumber` = ? WHERE `id` = ?",
                        arrayOf(normalizedLabel, normalizedNumber, chapter.id),
                    )
                }
            }
        }
    }

val MIGRATION_6_7 =
    object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `chapter` ADD COLUMN `isForecastEligible` INTEGER NOT NULL DEFAULT 0",
            )
            db.execSQL(
                """
                UPDATE `chapter`
                SET `isForecastEligible` = 1
                WHERE `firstDetectedAtEpochMillis` > (
                    SELECT `createdAtEpochMillis`
                    FROM `manga`
                    WHERE `manga`.`id` = `chapter`.`mangaId`
                )
                AND EXISTS (
                    SELECT 1
                    FROM `check_attempt`
                    WHERE `check_attempt`.`mangaId` = `chapter`.`mangaId`
                      AND `check_attempt`.`outcome` = 'SUCCESS'
                      AND COALESCE(
                          `check_attempt`.`finishedAtEpochMillis`,
                          `check_attempt`.`startedAtEpochMillis`
                      ) = `chapter`.`firstDetectedAtEpochMillis`
                )
                """.trimIndent(),
            )
        }
    }

val MIGRATION_7_8 =
    object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `manga` ADD COLUMN `rating` INTEGER")
        }
    }

val MIGRATION_8_9 =
    object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `manga` ADD COLUMN `isSecret` INTEGER NOT NULL DEFAULT 0",
            )
            db.execSQL("ALTER TABLE `manga` ADD COLUMN `secretSiteKey` TEXT")
            db.execSQL(
                "ALTER TABLE `chapter` ADD COLUMN `isMuted` INTEGER NOT NULL DEFAULT 0",
            )
            db.execSQL(
                """
                UPDATE `manga`
                SET `isSecret` = 1
                WHERE `normalizedDomain` IN ('bakai.org', 'mundohentaioficial.com')
                """.trimIndent(),
            )
            seedSecretSources(db, mundoHentaiMonitoringEnabled = false)
        }
    }

val MIGRATION_9_10 =
    object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `manga` ADD COLUMN `isMuted` INTEGER NOT NULL DEFAULT 0",
            )
            db.execSQL(
                """
                UPDATE `monitoring_settings`
                SET `isEnabled` = 0
                WHERE `mangaId` IN (
                    SELECT `id` FROM `manga` WHERE `secretSiteKey` = 'mundo-hentai'
                )
                """.trimIndent(),
            )
        }
    }

val MIGRATION_10_11 =
    object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                UPDATE `monitoring_settings`
                SET `isEnabled` = 1
                WHERE `mangaId` IN (
                    SELECT `id` FROM `manga` WHERE `secretSiteKey` = 'mundo-hentai'
                )
                """.trimIndent(),
            )
        }
    }

val MIGRATION_11_12 =
    object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `chapter` ADD COLUMN `previewImageUrl` TEXT")
        }
    }

internal fun seedSecretSources(
    db: SupportSQLiteDatabase,
    mundoHentaiMonitoringEnabled: Boolean = true,
) {
    insertSecretSiteIfMissing(
        db = db,
        id = "secret-site-bakai",
        key = "bakai",
        title = "Bakai",
        domain = "bakai.org",
        url = "https://bakai.org/",
    )
    insertSecretSiteIfMissing(
        db = db,
        id = "secret-site-mundo-hentai",
        key = "mundo-hentai",
        title = "Mundo Hentai",
        domain = "mundohentaioficial.com",
        url = "https://mundohentaioficial.com/",
        monitoringEnabled = mundoHentaiMonitoringEnabled,
    )
}

private fun insertSecretSiteIfMissing(
    db: SupportSQLiteDatabase,
    id: String,
    key: String,
    title: String,
    domain: String,
    url: String,
    monitoringEnabled: Boolean = true,
) {
    var siteMangaId: String? = null
    db.query(
        "SELECT `id` FROM `manga` WHERE `normalizedDomain` = ? AND `seriesUrl` = ? LIMIT 1",
        arrayOf(domain, url),
    ).use { cursor ->
        if (cursor.moveToFirst()) siteMangaId = cursor.getString(0)
    }
    if (siteMangaId == null) {
        db.execSQL(
            """
            INSERT OR IGNORE INTO `manga` (
                `id`, `title`, `originalCoverUrl`, `seriesUrl`, `entryChapterUrl`,
                `normalizedDomain`, `createdAtEpochMillis`, `updatedAtEpochMillis`,
                `customCoverUri`, `status`, `isFavorite`, `rating`, `isSecret`, `secretSiteKey`
            ) VALUES (?, ?, NULL, ?, ?, ?, 0, 0, NULL, 'READING', 0, NULL, 1, ?)
            """.trimIndent(),
            arrayOf(id, title, url, url, domain, key),
        )
        siteMangaId = id
    } else {
        db.execSQL(
            "UPDATE `manga` SET `isSecret` = 1, `secretSiteKey` = ? WHERE `id` = ?",
            arrayOf(key, siteMangaId),
        )
    }
    db.execSQL(
        """
        INSERT OR IGNORE INTO `monitoring_settings` (
            `mangaId`, `isEnabled`, `lastAttemptAtEpochMillis`,
            `lastSuccessAtEpochMillis`, `lastOutcome`
        ) VALUES (?, ?, NULL, NULL, NULL)
        """.trimIndent(),
        arrayOf<Any?>(siteMangaId, if (monitoringEnabled) 1 else 0),
    )
}
