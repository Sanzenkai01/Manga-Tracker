package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchFailureCode
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.data.network.JsonDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.JsonFetchResult
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.parsers.site.MangaDexParser
import org.json.JSONException
import org.json.JSONObject

class MangaDexDocumentFetcher(
    private val htmlFetcher: HtmlDocumentFetcher,
    private val jsonFetcher: JsonDocumentFetcher,
    deviceLanguage: String,
) : HtmlDocumentFetcher {
    private val preferredLanguage = if (deviceLanguage.equals("pt", ignoreCase = true)) {
        "pt-br"
    } else {
        "en"
    }

    override suspend fun fetch(rawUrl: String): HtmlFetchResult {
        val route = MangaDexParser.routeFor(rawUrl) ?: return htmlFetcher.fetch(rawUrl)
        val resolution = when (route.type) {
            MangaDexParser.EntityType.MANGA -> MangaResolution(route.id, null)
            MangaDexParser.EntityType.CHAPTER -> when (
                val result = jsonFetcher.fetch(
                    "${MangaDexParser.API_ROOT}/chapter/${route.id}?includes%5B%5D=manga",
                )
            ) {
                is JsonFetchResult.Failure -> return result.asFetchFailure()
                is JsonFetchResult.Success -> {
                    val mangaId = try {
                        mangaIdFromChapter(result.json, route.id)
                    } catch (_: JSONException) {
                        null
                    }
                    if (mangaId == null) {
                        return invalidApiResponse(
                            "The MangaDex chapter response could not be matched to a manga.",
                            "Não foi possível associar a resposta do capítulo do MangaDex a um mangá.",
                        )
                    }
                    MangaResolution(
                        mangaId = mangaId,
                        chapterResponse = result.json,
                    )
                }
            }
        }
        val mangaId = resolution.mangaId

        val mangaResponse = when (
            val result = jsonFetcher.fetch(
                "${MangaDexParser.API_ROOT}/manga/$mangaId?includes%5B%5D=cover_art",
            )
        ) {
            is JsonFetchResult.Failure -> return result.asFetchFailure()
            is JsonFetchResult.Success -> result.json
        }
        val feedUrl = buildString {
            append("${MangaDexParser.API_ROOT}/manga/$mangaId/feed")
            append("?limit=$MAX_FEED_ENTRIES")
            append("&order%5Bchapter%5D=desc")
            translationLanguages().forEach { language ->
                append("&translatedLanguage%5B%5D=$language")
            }
        }
        val chaptersResponse = when (val result = jsonFetcher.fetch(feedUrl)) {
            is JsonFetchResult.Failure -> return result.asFetchFailure()
            is JsonFetchResult.Success -> result.json
        }

        val seriesUrl = "https://${route.host}/title/$mangaId"
        val supplementalData = buildMap {
            put(MangaDexParser.MANGA_ID_KEY, mangaId)
            put(MangaDexParser.PREFERRED_LANGUAGE_KEY, preferredLanguage)
            put(MangaDexParser.MANGA_RESPONSE_KEY, mangaResponse)
            put(MangaDexParser.CHAPTERS_RESPONSE_KEY, chaptersResponse)
            resolution.chapterResponse?.let { put(MangaDexParser.CHAPTER_RESPONSE_KEY, it) }
        }
        return HtmlFetchResult.Success(
            ParserDocument(
                pageUrl = seriesUrl,
                contentType = "application/json",
                html = "",
                requestedUrl = rawUrl,
                supplementalData = supplementalData,
            ),
        )
    }

    private fun mangaIdFromChapter(rawJson: String, expectedChapterId: String): String? {
        val root = JSONObject(rawJson)
        val data = root.optJSONObject("data") ?: return null
        if (root.optString("result") != "ok" ||
            root.optString("response") != "entity" ||
            data.optString("type") != "chapter" ||
            data.optString("id") != expectedChapterId
        ) {
            return null
        }
        val relationships = data.optJSONArray("relationships") ?: return null
        for (index in 0 until relationships.length()) {
            val relationship = relationships.optJSONObject(index) ?: continue
            val id = relationship.optString("id")
            if (relationship.optString("type") == "manga" &&
                MangaDexParser.routeFor("${MangaDexParser.MANGADEX_WEB_ROOT}/title/$id") != null
            ) {
                return id.lowercase()
            }
        }
        return null
    }

    private fun translationLanguages(): List<String> =
        listOf(preferredLanguage, if (preferredLanguage == "en") "pt-br" else "en")

    private fun JsonFetchResult.Failure.asFetchFailure() =
        HtmlFetchResult.Failure(reason = reason, code = code)

    private fun invalidApiResponse(english: String, portuguese: String) =
        HtmlFetchResult.Failure(
            reason = localizedMessage(english, portuguese),
            code = HtmlFetchFailureCode.NOT_JSON,
        )

    private data class MangaResolution(
        val mangaId: String,
        val chapterResponse: String?,
    )

    private companion object {
        const val MAX_FEED_ENTRIES = 100
    }
}
