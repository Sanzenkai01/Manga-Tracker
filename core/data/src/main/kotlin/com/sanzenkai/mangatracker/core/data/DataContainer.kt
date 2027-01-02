package com.sanzenkai.mangatracker.core.data

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sanzenkai.mangatracker.core.data.local.MangaTrackerDatabase
import com.sanzenkai.mangatracker.core.data.local.seedSecretSources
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
import com.sanzenkai.mangatracker.core.data.network.SafeHtmlFetcher
import com.sanzenkai.mangatracker.core.data.network.SafeJsonFetcher
import com.sanzenkai.mangatracker.core.data.preferences.DataStoreLibraryPreferencesRepository
import com.sanzenkai.mangatracker.core.data.preferences.DataStoreSiteProblemNotificationRepository
import com.sanzenkai.mangatracker.core.data.repository.RoomMangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.LibraryPreferencesRepository
import com.sanzenkai.mangatracker.core.domain.repository.AutomaticBackupPreferencesRepository
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaBackupRepository
import com.sanzenkai.mangatracker.core.domain.repository.SiteProblemNotificationRepository

class DataContainer(context: Context) {
    val safeHtmlFetcher = SafeHtmlFetcher()
    val safeJsonFetcher = SafeJsonFetcher(
        requestHeadersByHost = mapOf(
            "api.imperiodabritannia.net" to mapOf("X-NoEncryptionBritta" to "1"),
        ),
    )

    private val database = Room.databaseBuilder(
        context.applicationContext,
        MangaTrackerDatabase::class.java,
        DATABASE_NAME,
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
    ).addCallback(
        object : RoomDatabase.Callback() {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                seedSecretSources(db)
            }
        },
    )
        .build()

    private val roomMangaRepository = RoomMangaRepository(database)
    val mangaRepository: MangaRepository = roomMangaRepository
    val secretMangaRepository: SecretMangaRepository = roomMangaRepository
    val secretMangaBackupRepository: SecretMangaBackupRepository = roomMangaRepository
    private val preferencesRepository = DataStoreLibraryPreferencesRepository(context)
    val libraryPreferencesRepository: LibraryPreferencesRepository = preferencesRepository
    val automaticBackupPreferencesRepository: AutomaticBackupPreferencesRepository =
        preferencesRepository
    val siteProblemNotificationRepository: SiteProblemNotificationRepository =
        DataStoreSiteProblemNotificationRepository(context)

    private companion object {
        const val DATABASE_NAME = "manga_tracker.db"
    }
}
