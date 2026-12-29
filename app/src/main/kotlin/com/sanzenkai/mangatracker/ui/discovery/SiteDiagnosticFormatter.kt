package com.sanzenkai.mangatracker.ui.discovery

import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import java.net.URI

internal object SiteDiagnosticFormatter {
    private val urlPattern = Regex("(?i)https?://[^\\s]+")
    private val emailPattern = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val secretPattern = Regex(
        "(?i)\\b(token|access_token|api_key|password|email|user)=([^\\s&]+)",
    )

    fun format(
        siteLabel: String,
        reasonLabel: String,
        rawUrl: String,
        rawReason: String,
    ): String =
        "$siteLabel: ${sanitizedOrigin(rawUrl)}\n$reasonLabel: ${sanitizeReason(rawReason)}"

    private fun sanitizedOrigin(rawUrl: String): String {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull()
            ?: return "(invalid address)"
        val scheme = uri.scheme?.lowercase()
            ?.takeIf { it == "http" || it == "https" }
            ?: return "(invalid address)"
        if (uri.rawUserInfo != null) return "(invalid address)"
        val host = uri.host
            ?.let(DomainNormalizer::normalizeHost)
            ?: return "(invalid address)"
        val port = uri.port.takeIf { it >= 0 && it != defaultPort(scheme) }
        val addressHost = if (host.contains(':')) "[$host]" else host
        return "$scheme://$addressHost${port?.let { ":$it" }.orEmpty()}"
    }

    private fun sanitizeReason(rawReason: String): String {
        val sanitized = rawReason
            .replace(urlPattern, "[link]")
            .replace(emailPattern, "[email]")
            .replace(secretPattern) { match -> "${match.groupValues[1]}=[redacted]" }
            .filter { it == '\n' || it == '\t' || it >= ' ' }
            .trim()
            .take(MAX_REASON_LENGTH)
        return sanitized.ifBlank { "Unspecified error" }
    }

    private fun defaultPort(scheme: String) = if (scheme == "https") 443 else 80

    private const val MAX_REASON_LENGTH = 300
}
