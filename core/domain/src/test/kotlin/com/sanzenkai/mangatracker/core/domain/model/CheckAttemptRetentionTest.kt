package com.sanzenkai.mangatracker.core.domain.model

import org.junit.Assert.assertTrue
import org.junit.Test

class CheckAttemptRetentionTest {
    @Test
    fun retainsAnActiveAutomaticVerificationBlockOutsideTheRecentWindow() {
        val verificationBlock = CheckAttempt(
            id = "verification-block",
            mangaId = "manga-1",
            trigger = "AUTOMATIC",
            startedAtEpochMillis = 0L,
            finishedAtEpochMillis = 0L,
            outcome = "FAILURE",
            errorCode = "AUTOMATIC_VERIFICATION_BLOCKED",
        )
        val recentAttempts = (1L..CheckAttemptRetention.MAX_RECENT_ATTEMPTS_PER_MANGA).map { timestamp ->
            CheckAttempt(
                id = "network-$timestamp",
                mangaId = "manga-1",
                trigger = "AUTOMATIC",
                startedAtEpochMillis = timestamp,
                finishedAtEpochMillis = timestamp,
                outcome = "FAILURE",
                errorCode = "NETWORK_ERROR",
            )
        }

        val retained = CheckAttemptRetention.retain(listOf(verificationBlock) + recentAttempts)

        assertTrue(retained.contains(verificationBlock))
    }
}
