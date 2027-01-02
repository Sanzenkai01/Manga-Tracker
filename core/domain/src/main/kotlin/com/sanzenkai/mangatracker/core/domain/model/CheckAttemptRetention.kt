package com.sanzenkai.mangatracker.core.domain.model

object CheckAttemptRetention {
    const val MAX_RECENT_ATTEMPTS_PER_MANGA = 100

    private val siteProblemErrorCodes = setOf(
        "ACCESS_BLOCKED",
        "AUTOMATIC_VERIFICATION_BLOCKED",
        "RATE_LIMITED",
        "PAGE_UNAVAILABLE",
        "SERVER_ERROR",
        "HTTP_ERROR",
        "REDIRECT_BLOCKED",
        "TOO_MANY_REDIRECTS",
        "NOT_HTML",
        "NOT_JSON",
        "EMPTY_BODY",
        "RESPONSE_TOO_LARGE",
        "INVALID_HTML",
        "UNSUPPORTED_DYNAMIC_CONTENT",
        "INCOMPLETE_CHAPTER_LIST",
        "NO_MATCH",
        "PARSER_EXCEPTION",
    )

    fun retain(attempts: List<CheckAttempt>): List<CheckAttempt> {
        if (attempts.size <= MAX_RECENT_ATTEMPTS_PER_MANGA) return attempts

        val latestSuccessAt = attempts.asSequence()
            .filter { it.outcome == "SUCCESS" }
            .maxOfOrNull(CheckAttempt::effectiveTimestamp)
        val latestAttempts = attempts.sortedWith(
            compareByDescending<CheckAttempt>(CheckAttempt::effectiveTimestamp)
                .thenByDescending(CheckAttempt::id),
        ).take(MAX_RECENT_ATTEMPTS_PER_MANGA)
        val latestSuccess = attempts
            .filter { it.outcome == "SUCCESS" }
            .maxWithOrNull(
                compareBy<CheckAttempt>(CheckAttempt::effectiveTimestamp)
                    .thenBy(CheckAttempt::id),
            )
        val activeSiteFailures = attempts.filter { attempt ->
            attempt.outcome in SITE_FAILURE_OUTCOMES &&
                attempt.errorCode in siteProblemErrorCodes &&
                (latestSuccessAt == null || attempt.effectiveTimestamp > latestSuccessAt)
        }

        return (latestAttempts + listOfNotNull(latestSuccess) + activeSiteFailures)
            .distinctBy(CheckAttempt::id)
            .sortedWith(
                compareBy<CheckAttempt>(CheckAttempt::effectiveTimestamp)
                    .thenBy(CheckAttempt::id),
            )
    }

    private val SITE_FAILURE_OUTCOMES = setOf("FAILURE", "INCOMPLETE_LIST")

}

private val CheckAttempt.effectiveTimestamp: Long
    get() = finishedAtEpochMillis ?: startedAtEpochMillis
