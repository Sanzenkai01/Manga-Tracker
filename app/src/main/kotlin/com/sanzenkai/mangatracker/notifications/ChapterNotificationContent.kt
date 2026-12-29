package com.sanzenkai.mangatracker.notifications

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.sanzenkai.mangatracker.MainActivity
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import java.math.BigDecimal
import java.net.URI
import java.net.URISyntaxException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal const val EXTRA_MANGA_ID = "com.sanzenkai.mangatracker.extra.MANGA_ID"
internal const val EXTRA_MANGA_TITLE = "com.sanzenkai.mangatracker.extra.MANGA_TITLE"
internal const val EXTRA_SITE_NAME = "com.sanzenkai.mangatracker.extra.SITE_NAME"
internal const val EXTRA_CHAPTER_LABELS = "com.sanzenkai.mangatracker.extra.CHAPTER_LABELS"
internal const val EXTRA_CHAPTER_NUMBERS = "com.sanzenkai.mangatracker.extra.CHAPTER_NUMBERS"
internal const val EXTRA_CHAPTER_URLS = "com.sanzenkai.mangatracker.extra.CHAPTER_URLS"
internal const val EXTRA_CHAPTER_DETECTED_AT = "com.sanzenkai.mangatracker.extra.CHAPTER_DETECTED_AT"

internal data class NotificationChapter(
    val mangaId: String,
    val id: String,
    val label: String,
    val normalizedNumber: String?,
    val url: String,
    val detectedAtEpochMillis: Long,
    val uri: Uri,
)

internal class ChapterNotificationContent(context: Context) {
    private val context = context.applicationContext

    fun buildNotification(
        mangaId: String,
        mangaTitle: String,
        normalizedDomain: String,
        chapters: List<NotificationChapter>,
        cover: Bitmap?,
        silentUpdate: Boolean = false,
    ): Notification {
        val grouped = chapters.size > 1
        val latestChapter = latestChapter(chapters)
        val title = mangaTitle.notificationSafeText()
        val siteName = normalizedDomain
            .removePrefix("www.")
            .notificationSafeText()
        val detectedAt = latestChapter.detectedAtEpochMillis
        val formattedTime = Instant.ofEpochMilli(detectedAt)
            .atZone(ZoneId.systemDefault())
            .format(
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withLocale(Locale.getDefault()),
            )
        val content = if (grouped) {
            context.resources.getQuantityString(
                R.plurals.notification_grouped_chapter_count,
                chapters.size,
                chapters.size,
                formatChapterRange(chapters),
            )
        } else {
            context.getString(
                R.string.notification_chapter_content,
                latestChapter.label.notificationSafeText(),
                siteName,
                formattedTime,
            )
        }
        val openIntent = createOpenChapterPendingIntent(latestChapter.id, latestChapter.uri)
        val markReadIntent = createMarkReadPendingIntent(mangaId, chapters)
        val builder = NotificationCompat.Builder(context, ChapterNotificationManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_manga)
            .setContentTitle(title)
            .setContentText(content)
            .setWhen(detectedAt)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setOnlyAlertOnce(grouped || silentUpdate)
            .setGroup(ChapterNotificationManager.GROUP_KEY)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setContentIntent(openIntent)
            .addExtras(notificationExtras(mangaId, title, siteName, chapters))
            .addAction(
                R.drawable.ic_notification_manga,
                context.getString(
                    if (grouped) R.string.notification_open_latest_chapter
                    else R.string.notification_open_chapter,
                ),
                openIntent,
            )
            .addAction(
                R.drawable.ic_notification_manga,
                context.getString(
                    if (grouped) R.string.notification_mark_group_read
                    else R.string.notification_mark_read,
                ),
                markReadIntent,
            )

        if (cover != null) {
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(cover)
                    .setSummaryText(content),
            )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(content))
        }
        return builder.build()
    }

    fun notificationChapters(extras: Bundle): List<NotificationChapter> {
        val ids = extras.getStringArrayList(MarkChapterReadReceiver.EXTRA_CHAPTER_IDS) ?: return emptyList()
        val labels = extras.getStringArrayList(EXTRA_CHAPTER_LABELS) ?: return emptyList()
        val numbers = extras.getStringArrayList(EXTRA_CHAPTER_NUMBERS) ?: return emptyList()
        val urls = extras.getStringArrayList(EXTRA_CHAPTER_URLS) ?: return emptyList()
        val detectedAt = extras.getLongArray(EXTRA_CHAPTER_DETECTED_AT) ?: return emptyList()
        if (ids.size != labels.size ||
            ids.size != numbers.size ||
            ids.size != urls.size ||
            ids.size != detectedAt.size
        ) {
            Log.w(TAG, "Could not update a grouped notification with incomplete chapter metadata.")
            return emptyList()
        }
        return ids.indices.mapNotNull { index ->
            val uri = validatedChapterUri(urls[index]) ?: return@mapNotNull null
            NotificationChapter(
                mangaId = extras.getString(EXTRA_MANGA_ID).orEmpty(),
                id = ids[index],
                label = labels[index],
                normalizedNumber = numbers[index].ifBlank { null },
                url = urls[index],
                detectedAtEpochMillis = detectedAt[index],
                uri = uri,
            )
        }
    }

    fun createOpenMangaPendingIntent(mangaId: String, episodeId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(
                Uri.Builder()
                    .scheme(INTENT_SCHEME)
                    .authority(SITE_PROBLEM_INTENT_AUTHORITY)
                    .appendPath(mangaId)
                    .appendPath(episodeId)
                    .build(),
            )
            .putExtra(EXTRA_MANGA_ID, mangaId)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            requestCode(mangaId, episodeId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun sanitizeText(value: String): String =
        value.filterNot { it.isISOControl() }
            .trim()
            .take(MAX_NOTIFICATION_TEXT_LENGTH)
            .ifBlank { context.getString(R.string.notification_unknown_value) }

    private fun notificationExtras(
        mangaId: String,
        mangaTitle: String,
        siteName: String,
        chapters: List<NotificationChapter>,
    ) = Bundle().apply {
        putString(EXTRA_MANGA_ID, mangaId)
        putString(EXTRA_MANGA_TITLE, mangaTitle)
        putString(EXTRA_SITE_NAME, siteName)
        putStringArrayList(
            MarkChapterReadReceiver.EXTRA_CHAPTER_IDS,
            ArrayList(chapters.map { it.id }),
        )
        putStringArrayList(EXTRA_CHAPTER_LABELS, ArrayList(chapters.map { it.label }))
        putStringArrayList(EXTRA_CHAPTER_NUMBERS, ArrayList(chapters.map { it.normalizedNumber.orEmpty() }))
        putStringArrayList(EXTRA_CHAPTER_URLS, ArrayList(chapters.map { it.url }))
        putLongArray(EXTRA_CHAPTER_DETECTED_AT, chapters.map { it.detectedAtEpochMillis }.toLongArray())
    }

    fun orderChaptersForDisplay(chapters: List<NotificationChapter>): List<NotificationChapter> =
        chapters.sortedWith(
            compareBy<NotificationChapter> { it.normalizedNumber?.toBigDecimalOrNull() == null }
                .thenBy { it.normalizedNumber?.toBigDecimalOrNull() }
                .thenBy { it.detectedAtEpochMillis }
                .thenBy { it.id },
        )

    private fun latestChapter(chapters: List<NotificationChapter>): NotificationChapter =
        chapters.maxWithOrNull(
            compareBy<NotificationChapter> { it.normalizedNumber?.toBigDecimalOrNull() }
                .thenBy { it.detectedAtEpochMillis },
        ) ?: chapters.last()

    private fun formatChapterRange(chapters: List<NotificationChapter>): String {
        val numbers = chapters.map { it.normalizedNumber?.toBigDecimalOrNull() }
        if (numbers.all { it != null } && numbers.size > 1) {
            val numericValues = numbers.filterNotNull()
            val consecutive = numericValues.zipWithNext().all { (first, second) ->
                second.subtract(first).compareTo(BigDecimal.ONE) == 0
            }
            if (consecutive) {
                return "${numericValues.first().normalizedChapterNumber()}–${numericValues.last().normalizedChapterNumber()}"
            }
        }
        return chapters.joinToString(", ") { chapter ->
            chapter.normalizedNumber?.toBigDecimalOrNull()
                ?.normalizedChapterNumber()
                ?: chapter.label.notificationSafeText()
        }
    }

    private fun BigDecimal.normalizedChapterNumber(): String =
        stripTrailingZeros().toPlainString()

    private fun createOpenChapterPendingIntent(
        chapterId: String,
        chapterUri: Uri,
    ): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, chapterUri)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            requestCode(chapterId, OPEN_ACTION_SUFFIX),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createMarkReadPendingIntent(
        mangaId: String,
        chapters: List<NotificationChapter>,
    ): PendingIntent {
        val grouped = chapters.size > 1
        val chapterId = chapters.singleOrNull()?.id
        val chapterIds = chapters.map { it.id }
        val intent = Intent(context, MarkChapterReadReceiver::class.java)
            .setAction(MarkChapterReadReceiver.ACTION_MARK_READ)
            .setData(
                Uri.Builder()
                    .scheme(INTENT_SCHEME)
                    .authority(if (grouped) MANGA_INTENT_AUTHORITY else INTENT_AUTHORITY)
                    .appendPath(if (grouped) mangaId else chapterId.orEmpty())
                    .appendPath(MARK_READ_ACTION_SUFFIX)
                    .build(),
            )
            .putStringArrayListExtra(
                MarkChapterReadReceiver.EXTRA_CHAPTER_IDS,
                ArrayList(chapterIds),
            )
        if (!grouped && chapterId != null) {
            intent.putExtra(MarkChapterReadReceiver.EXTRA_CHAPTER_ID, chapterId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(if (grouped) mangaId else chapterId.orEmpty(), MARK_READ_ACTION_SUFFIX),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun String.notificationSafeText(): String = sanitizeText(this)

    private fun requestCode(chapterId: String, action: String): Int =
        "$chapterId:$action".hashCode()

    private companion object {
        const val TAG = "ChapterNotifications"
        const val MAX_NOTIFICATION_TEXT_LENGTH = 200
        const val OPEN_ACTION_SUFFIX = "open"
        const val MARK_READ_ACTION_SUFFIX = "mark-read"
        const val INTENT_SCHEME = "manga-tracker"
        const val INTENT_AUTHORITY = "chapter"
        const val MANGA_INTENT_AUTHORITY = "manga"
        const val SITE_PROBLEM_INTENT_AUTHORITY = "monitoring-problem"
    }
}

internal fun validatedChapterUri(rawUrl: String): Uri? =
    try {
        val uri = URI(rawUrl)
        val scheme = uri.scheme?.lowercase()
        if (scheme !in setOf("http", "https") ||
            uri.host.isNullOrBlank() ||
            uri.userInfo != null ||
            (uri.port != -1 && uri.port !in setOf(80, 443))
        ) {
            null
        } else {
            uri.toASCIIString().toUri()
        }
    } catch (_: URISyntaxException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
