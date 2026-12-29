package com.sanzenkai.mangatracker.monitoring

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaUpdateRetryPolicyTest {
    @Test
    fun retriesTransientFailuresOnlyBeforeTheThirdRetryAttempt() {
        assertTrue(MangaUpdateRetryPolicy.shouldRetry(retryable = true, runAttemptCount = 0))
        assertTrue(MangaUpdateRetryPolicy.shouldRetry(retryable = true, runAttemptCount = 2))
        assertFalse(MangaUpdateRetryPolicy.shouldRetry(retryable = true, runAttemptCount = 3))
        assertFalse(MangaUpdateRetryPolicy.shouldRetry(retryable = false, runAttemptCount = 0))
    }
}
