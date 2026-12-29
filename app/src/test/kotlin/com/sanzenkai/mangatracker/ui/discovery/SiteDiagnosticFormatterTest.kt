package com.sanzenkai.mangatracker.ui.discovery

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteDiagnosticFormatterTest {
    @Test
    fun formatKeepsOnlySiteOriginAndRedactsPersonalOrSecretValues() {
        val diagnostic = SiteDiagnosticFormatter.format(
            siteLabel = "Site",
            reasonLabel = "Reason",
            rawUrl = "https://example.test/private/user?email=reader@example.com#chapter",
            rawReason = "Failed at https://example.test/private?token=secret and reader@example.com token=abc123",
        )

        assertTrue(diagnostic.contains("Site: https://example.test"))
        assertTrue(diagnostic.contains("Reason: Failed at [link] and [email] token=[redacted]"))
        assertFalse(diagnostic.contains("/private"))
        assertFalse(diagnostic.contains("reader@example.com"))
        assertFalse(diagnostic.contains("secret"))
        assertFalse(diagnostic.contains("abc123"))
    }

    @Test
    fun invalidOrCredentialBearingAddressIsNotCopiedVerbatim() {
        val diagnostic = SiteDiagnosticFormatter.format(
            siteLabel = "Site",
            reasonLabel = "Reason",
            rawUrl = "https://reader:password@example.test/private",
            rawReason = "Cannot parse",
        )

        assertTrue(diagnostic.contains("(invalid address)"))
        assertFalse(diagnostic.contains("reader"))
        assertFalse(diagnostic.contains("password"))
        assertFalse(diagnostic.contains("/private"))
    }
}
