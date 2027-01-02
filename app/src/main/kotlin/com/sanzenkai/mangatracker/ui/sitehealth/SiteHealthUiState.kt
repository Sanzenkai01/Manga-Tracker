package com.sanzenkai.mangatracker.ui.sitehealth

import com.sanzenkai.mangatracker.monitoring.MANGA_CHECK_ERROR_AUTOMATIC_VERIFICATION_BLOCKED

data class SiteHealthUiState(
    val isLoading: Boolean = true,
    val mangas: List<SiteHealthManga> = emptyList(),
    val retryingMangaId: String? = null,
    val message: String? = null,
    val isMessageError: Boolean = false,
    val error: String? = null,
)

data class SiteHealthManga(
    val id: String,
    val title: String,
    val lastSuccessfulCheckAtEpochMillis: Long?,
    val reason: SiteHealthReason,
    val siteUrl: String?,
    val configurationUrl: String?,
)

enum class SiteHealthReason {
    AUTOMATIC_VERIFICATION_BLOCKED,
    ACCESS_BLOCKED,
    RATE_LIMITED,
    SERVER_ERROR,
    PAGE_CHANGED,
    UNKNOWN;

    companion object {
        fun fromErrorCode(errorCode: String?): SiteHealthReason =
            when (errorCode) {
                MANGA_CHECK_ERROR_AUTOMATIC_VERIFICATION_BLOCKED ->
                    AUTOMATIC_VERIFICATION_BLOCKED
                "ACCESS_BLOCKED", "REDIRECT_BLOCKED", "TOO_MANY_REDIRECTS" ->
                    ACCESS_BLOCKED
                "RATE_LIMITED" -> RATE_LIMITED
                "PAGE_UNAVAILABLE", "SERVER_ERROR", "HTTP_ERROR" -> SERVER_ERROR
                "NOT_HTML", "NOT_JSON", "EMPTY_BODY", "RESPONSE_TOO_LARGE", "INVALID_HTML",
                "UNSUPPORTED_DYNAMIC_CONTENT", "INCOMPLETE_CHAPTER_LIST", "NO_MATCH",
                "PARSER_EXCEPTION" -> PAGE_CHANGED
                else -> UNKNOWN
            }
    }
}
