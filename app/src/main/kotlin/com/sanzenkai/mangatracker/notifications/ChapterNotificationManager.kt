package com.sanzenkai.mangatracker.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter

class ChapterNotificationManager(
    context: Context,
    private val coverBitmapLoader: CoverBitmapLoader = SafeCoverBitmapLoader(),
) : ChapterNotificationPublisher {
    private val context = context.applicationContext
    private val notificationManager = NotificationManagerCompat.from(this.context)
    private val platformManager = this.context.getSystemService(NotificationManager::class.java)
    private val notificationContent = ChapterNotificationContent(this.context)

    override fun ensureChannel() {
        platformManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
            },
        )
        platformManager.createNotificationChannel(
            NotificationChannel(
                SITE_PROBLEM_CHANNEL_ID,
                context.getString(R.string.notification_channel_monitoring_problem_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_monitoring_problem_description)
            },
        )
    }

    override suspend fun publishNewChapters(
        manga: Manga,
        chapters: List<TrackedChapter>,
    ): Set<String> {
        if (chapters.isEmpty() || !canPostNotifications()) return emptySet()
        ensureChannel()

        val eligibleChapters = chapters.filter { !it.isRead && it.notificationPostedAtEpochMillis == null }
        val validChapters = eligibleChapters.mapNotNull { chapter ->
            validatedChapterUri(chapter.url)
                ?.let { chapterUri ->
                    NotificationChapter(
                        mangaId = chapter.mangaId,
                        id = chapter.id,
                        label = chapter.label,
                        normalizedNumber = chapter.normalizedNumber,
                        url = chapter.url,
                        detectedAtEpochMillis = chapter.firstDetectedAtEpochMillis,
                        uri = chapterUri,
                    )
                }
                ?: run {
                    Log.w(TAG, "Skipped chapter notification with an invalid chapter link.")
                    null
                }
        }.distinctBy { it.id }
        if (validChapters.isEmpty()) return emptySet()

        val postedIds = mutableSetOf<String>()
        validChapters.groupBy { it.mangaId }.forEach { (mangaId, mangaChapters) ->
            if (mangaId != manga.id) {
                Log.w(TAG, "Skipped chapter notifications whose manga did not match the supplied manga.")
                return@forEach
            }
            val orderedChapters = notificationContent.orderChaptersForDisplay(mangaChapters)
            val cover = manga.originalCoverUrl?.let { coverBitmapLoader.load(it) }
            val notification = notificationContent.buildNotification(
                mangaId = manga.id,
                mangaTitle = manga.title,
                normalizedDomain = manga.normalizedDomain,
                chapters = orderedChapters,
                cover = cover,
            )
            val tag = if (orderedChapters.size > 1) {
                mangaNotificationTag(manga.id)
            } else {
                chapterNotificationTag(orderedChapters.single().id)
            }
            try {
                notificationManager.notify(tag, CHILD_NOTIFICATION_ID, notification)
                postedIds += orderedChapters.map { it.id }
            } catch (error: SecurityException) {
                Log.w(TAG, "Android denied posting new chapter notifications.", error)
            }
        }
        refreshGroupSummary()
        return postedIds
    }

    override fun cancelChapter(chapterId: String) {
        notificationManager.cancel(chapterNotificationTag(chapterId), CHILD_NOTIFICATION_ID)
        try {
            notificationManager.activeNotifications
                .filter { statusBarNotification ->
                    statusBarNotification.tag?.startsWith(MANGA_NOTIFICATION_TAG_PREFIX) == true &&
                        statusBarNotification.notification.extras
                            ?.getStringArrayList(MarkChapterReadReceiver.EXTRA_CHAPTER_IDS)
                            ?.contains(chapterId) == true
                }
                .forEach { statusBarNotification ->
                    val notification = statusBarNotification.notification
                    val extras = notification.extras
                    val storedChapterIds = extras
                        .getStringArrayList(MarkChapterReadReceiver.EXTRA_CHAPTER_IDS)
                        .orEmpty()
                    val storedChapters = notificationContent.notificationChapters(extras)
                    if (storedChapters.size != storedChapterIds.size) {
                        Log.w(TAG, "Could not update a grouped notification with incomplete chapter metadata.")
                        return@forEach
                    }
                    val remainingChapters = storedChapters
                        .filterNot { it.id == chapterId }
                    if (remainingChapters.isEmpty()) {
                        notificationManager.cancel(statusBarNotification.tag, statusBarNotification.id)
                        return@forEach
                    }

                    val mangaId = extras.getString(EXTRA_MANGA_ID)
                    val mangaTitle = extras.getString(EXTRA_MANGA_TITLE)
                    val normalizedDomain = extras.getString(EXTRA_SITE_NAME)
                    if (mangaId == null || mangaTitle == null || normalizedDomain == null) {
                        Log.w(TAG, "Could not update a grouped notification with incomplete metadata.")
                        return@forEach
                    }
                    val cover = BundleCompat.getParcelable(
                        extras,
                        Notification.EXTRA_PICTURE,
                        Bitmap::class.java,
                    )
                    val updated = notificationContent.buildNotification(
                        mangaId = mangaId,
                        mangaTitle = mangaTitle,
                        normalizedDomain = normalizedDomain,
                        chapters = remainingChapters,
                        cover = cover,
                        silentUpdate = true,
                    )
                    val updatedTag = if (remainingChapters.size > 1) {
                        mangaNotificationTag(mangaId)
                    } else {
                        chapterNotificationTag(remainingChapters.single().id)
                    }
                    notificationManager.cancel(statusBarNotification.tag, statusBarNotification.id)
                    notificationManager.notify(updatedTag, CHILD_NOTIFICATION_ID, updated)
                }
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied updating a grouped chapter notification.", error)
        }
        refreshGroupSummary()
    }

    override fun cancelMangaNotifications(mangaIds: Set<String>) {
        if (mangaIds.isEmpty()) return

        try {
            notificationManager.activeNotifications
                .filter { statusBarNotification ->
                    statusBarNotification.notification.extras
                        ?.getString(EXTRA_MANGA_ID)
                        ?.let(mangaIds::contains) == true
                }
                .forEach { statusBarNotification ->
                    notificationManager.cancel(
                        statusBarNotification.tag,
                        statusBarNotification.id,
                    )
                }
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied clearing notifications for removed manga.", error)
            return
        }
        refreshGroupSummary()
    }

    override fun canPostSiteProblemNotifications(): Boolean =
        canPostNotifications(SITE_PROBLEM_CHANNEL_ID)

    override suspend fun publishSiteMonitoringProblem(manga: Manga, episodeId: String): Boolean {
        if (!canPostSiteProblemNotifications()) return false
        ensureChannel()

        val content = context.getString(R.string.notification_monitoring_problem_body)
        val notification = NotificationCompat.Builder(context, SITE_PROBLEM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_manga)
            .setContentTitle(
                context.getString(
                    R.string.notification_monitoring_problem_title,
                    notificationContent.sanitizeText(manga.title),
                ),
            )
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(notificationContent.createOpenMangaPendingIntent(manga.id, episodeId))
            .addExtras(
                Bundle().apply {
                    putString(EXTRA_MANGA_ID, manga.id)
                },
            )
            .build()

        return try {
            notificationManager.notify(siteProblemNotificationTag(manga.id), SITE_PROBLEM_NOTIFICATION_ID, notification)
            true
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied posting the site monitoring problem notification.", error)
            false
        }
    }

    override fun clearSiteMonitoringProblem(mangaId: String) {
        notificationManager.cancel(siteProblemNotificationTag(mangaId), SITE_PROBLEM_NOTIFICATION_ID)
    }

    private fun chapterNotificationTag(chapterId: String) = "$CHAPTER_NOTIFICATION_TAG_PREFIX$chapterId"

    private fun mangaNotificationTag(mangaId: String) = "$MANGA_NOTIFICATION_TAG_PREFIX$mangaId"

    private fun siteProblemNotificationTag(mangaId: String) = "$SITE_PROBLEM_NOTIFICATION_TAG_PREFIX$mangaId"

    private fun refreshGroupSummary() {
        if (!canPostNotifications()) return
        val activeChildren = notificationManager.activeNotifications
            .filter {
                it.notification.group == GROUP_KEY &&
                    (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
        val mangaCount = activeChildren
            .mapNotNull { it.notification.extras?.getString(EXTRA_MANGA_ID) }
            .distinct()
            .size
        if (mangaCount < 2) {
            notificationManager.cancel(GROUP_SUMMARY_TAG, GROUP_SUMMARY_ID)
            return
        }

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(context.getString(R.string.notification_group_title))
            .setSummaryText(
                context.resources.getQuantityString(
                    R.plurals.notification_group_count,
                    mangaCount,
                    mangaCount,
                ),
            )
        activeChildren.take(MAX_GROUP_LINES).forEach { statusBarNotification ->
            val extras = statusBarNotification.notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            inboxStyle.addLine("$title: $text")
        }
        val summary = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_manga)
            .setContentTitle(context.getString(R.string.notification_group_title))
            .setContentText(
                context.resources.getQuantityString(
                    R.plurals.notification_group_count,
                    mangaCount,
                    mangaCount,
                ),
            )
            .setStyle(inboxStyle)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .build()
        try {
            notificationManager.notify(GROUP_SUMMARY_TAG, GROUP_SUMMARY_ID, summary)
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied posting the chapter notification group summary.", error)
        }
    }

    private fun canPostNotifications(): Boolean = canPostNotifications(CHANNEL_ID)

    private fun canPostNotifications(channelId: String): Boolean {
        if (!notificationManager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val channel = notificationManager.getNotificationChannel(channelId)
        if (channel?.importance == NotificationManager.IMPORTANCE_NONE) return false
        return true
    }

    companion object {
        const val CHANNEL_ID = "manga_new_chapters"
        const val SITE_PROBLEM_CHANNEL_ID = "manga_site_monitoring_problems"
        const val GROUP_KEY = "com.sanzenkai.mangatracker.NEW_CHAPTERS"
        const val CHILD_NOTIFICATION_ID = 0
        const val GROUP_SUMMARY_ID = 1
        const val GROUP_SUMMARY_TAG = "new-chapter-group-summary"
        const val CHAPTER_NOTIFICATION_TAG_PREFIX = "chapter:"
        const val MANGA_NOTIFICATION_TAG_PREFIX = "manga:"
        const val SITE_PROBLEM_NOTIFICATION_TAG_PREFIX = "site-problem:"
        private const val TAG = "ChapterNotifications"
        private const val MAX_GROUP_LINES = 5
        private const val SITE_PROBLEM_NOTIFICATION_ID = 2
    }
}

fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    ) {
        return false
    }
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return false
    return manager.getNotificationChannel(ChapterNotificationManager.CHANNEL_ID)
        ?.importance != NotificationManager.IMPORTANCE_NONE
}

fun hasMonitoringProblemNotificationPermission(context: Context): Boolean {
    if (!hasNotificationPermission(context)) return false
    return NotificationManagerCompat.from(context)
        .getNotificationChannel(ChapterNotificationManager.SITE_PROBLEM_CHANNEL_ID)
        ?.importance != NotificationManager.IMPORTANCE_NONE
}
