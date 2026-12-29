package com.sanzenkai.mangatracker.core.domain.model

import java.math.BigDecimal
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

object DemonicEvolutionChapterNumber {
    const val HOST = "demonicrevolution.com"

    private val chapterPathPattern =
        Regex("""(?i)^/manga/demonic-evolution-chapter-([0-9]+(?:-[0-9]+)?)/?$""")

    fun isSupportedHost(host: String): Boolean =
        host.lowercase(Locale.ROOT).removePrefix("www.") == HOST

    fun fromUrl(rawUrl: String): String? {
        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return null
        }
        val host = uri.host ?: return null
        if (!isSupportedHost(host) || uri.rawUserInfo != null) return null

        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        val expectedPort = when (scheme) {
            "http" -> 80
            "https" -> 443
            else -> return null
        }
        if (uri.port != -1 && uri.port != expectedPort) return null

        val rawNumber = chapterPathPattern.matchEntire(uri.path.orEmpty())
            ?.groupValues
            ?.getOrNull(1)
            ?: return null
        return rawNumber.replace('-', '.')
            .toBigDecimalOrNull()
            ?.stripTrailingZeros()
            ?.toPlainString()
    }
}
