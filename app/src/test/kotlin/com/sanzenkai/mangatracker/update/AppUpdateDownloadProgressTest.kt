package com.sanzenkai.mangatracker.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdateDownloadProgressTest {
    @Test
    fun exposesPercentForKnownDownloadSize() {
        val progress = AppUpdateDownloadProgress(
            downloadedBytes = 25L,
            totalBytes = 100L,
            speedBytesPerSecond = 10L,
        )

        assertEquals(0.25f, progress.fraction, 0.001f)
        assertEquals(25, progress.percentage)
    }

    @Test
    fun unknownDownloadSizeDoesNotReportFalsePercentage() {
        val progress = AppUpdateDownloadProgress(
            downloadedBytes = 25L,
            totalBytes = -1L,
            speedBytesPerSecond = 10L,
        )

        assertEquals(0f, progress.fraction, 0.001f)
        assertNull(progress.percentage)
    }
}
