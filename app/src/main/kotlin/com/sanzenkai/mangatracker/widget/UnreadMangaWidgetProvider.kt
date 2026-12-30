package com.sanzenkai.mangatracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.sanzenkai.mangatracker.MainActivity
import com.sanzenkai.mangatracker.MangaTrackerApplication
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class UnreadMangaWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateFromLibrary(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            updateFromLibrary(context)
        }
    }

    private fun updateFromLibrary(context: Context) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val application = context.applicationContext as MangaTrackerApplication
                val mangas = application.container.mangaRepository.observeLibrary().first()
                updateWidgets(context, mangas)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Could not refresh the unread manga widget.", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.sanzenkai.mangatracker.widget.REFRESH"
        const val ACTION_OPEN_MANGA = "com.sanzenkai.mangatracker.widget.OPEN_MANGA"
        const val EXTRA_MANGA_ID = "com.sanzenkai.mangatracker.widget.MANGA_ID"

        private const val TAG = "UnreadMangaWidget"
        private const val ROW_COUNT = 4

        private val ROW_IDS = intArrayOf(
            R.id.widget_manga_1,
            R.id.widget_manga_2,
            R.id.widget_manga_3,
            R.id.widget_manga_4,
        )

        fun updateWidgets(context: Context, library: List<MangaSummary>) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, UnreadMangaWidgetProvider::class.java)
            val widgetIds = appWidgetManager.getAppWidgetIds(component)
            if (widgetIds.isEmpty()) return

            val items = selectUnreadWidgetMangas(library)
            widgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.unread_manga_widget)
                ROW_IDS.forEachIndexed { index, viewId ->
                    val manga = items.getOrNull(index)
                    if (manga == null) {
                        views.setViewVisibility(viewId, View.GONE)
                    } else {
                        val count = manga.unreadChapterCount
                        views.setViewVisibility(viewId, View.VISIBLE)
                        views.setTextViewText(
                            viewId,
                            context.getString(R.string.widget_manga_row, manga.title, count),
                        )
                        views.setContentDescription(
                            viewId,
                            context.resources.getQuantityString(
                                R.plurals.widget_unread_accessibility,
                                count,
                                manga.title,
                                count,
                            ),
                        )
                        views.setOnClickPendingIntent(
                            viewId,
                            mangaPendingIntent(context, widgetId, index, manga.id),
                        )
                    }
                }
                views.setViewVisibility(
                    R.id.widget_empty,
                    if (items.isEmpty()) View.VISIBLE else View.GONE,
                )
                views.setOnClickPendingIntent(
                    R.id.widget_refresh,
                    refreshPendingIntent(context, widgetId),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_open_app,
                    openAppPendingIntent(context, widgetId),
                )
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private fun mangaPendingIntent(
            context: Context,
            widgetId: Int,
            rowIndex: Int,
            mangaId: String,
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN_MANGA)
                .putExtra(EXTRA_MANGA_ID, mangaId)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            return PendingIntent.getActivity(
                context,
                widgetId * ROW_COUNT + rowIndex,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun refreshPendingIntent(context: Context, widgetId: Int): PendingIntent {
            val intent = Intent(context, UnreadMangaWidgetProvider::class.java)
                .setAction(ACTION_REFRESH)
            return PendingIntent.getBroadcast(
                context,
                widgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun openAppPendingIntent(context: Context, widgetId: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return PendingIntent.getActivity(
                context,
                widgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

internal fun selectUnreadWidgetMangas(library: List<MangaSummary>): List<MangaSummary> =
    library.asSequence()
        .filter { it.unreadChapterCount > 0 }
        .sortedWith(
            compareByDescending<MangaSummary> { it.latestChapterAtEpochMillis ?: Long.MIN_VALUE }
                .thenBy { it.title.lowercase(Locale.ROOT) },
        )
        .take(4)
        .toList()
