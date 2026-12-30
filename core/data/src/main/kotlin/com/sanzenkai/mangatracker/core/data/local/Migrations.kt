package com.sanzenkai.mangatracker.core.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
