package com.sanzenkai.mangatracker.ui.sharing

import java.net.URI

object SharedMangaUrlExtractor {
    private const val MAX_SHARED_TEXT_LENGTH = 8_192
    private const val MAX_URL_LENGTH = 2_048
    private val urlPattern = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)

    fun extract(sharedText: String?): String? {
        val text = sharedText?.takeIf {
            it.isNotBlank() && it.length <= MAX_SHARED_TEXT_LENGTH
        } ?: return null

        return urlPattern.findAll(text)
            .map { trimTrailingPunctuation(it.value) }
            .firstNotNullOfOrNull(::validatedUrl)
    }

    private fun validatedUrl(candidate: String): String? {
        if (candidate.isBlank() || candidate.length > MAX_URL_LENGTH) return null
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank() || uri.rawUserInfo != null) return null
        if (uri.port == 0 || uri.port > 65_535) return null
        return candidate
    }

    private fun trimTrailingPunctuation(value: String): String {
        var candidate = value
        while (candidate.lastOrNull() in TRAILING_PUNCTUATION) {
            candidate = candidate.dropLast(1)
        }
        while (candidate.endsWith(")") && candidate.count { it == ')' } >
            candidate.count { it == '(' }
        ) {
            candidate = candidate.dropLast(1)
        }
        while (candidate.endsWith("]") && candidate.count { it == ']' } >
            candidate.count { it == '[' }
        ) {
            candidate = candidate.dropLast(1)
        }
        return candidate
    }

    private val TRAILING_PUNCTUATION = setOf('.', ',', ';', ':', '!', '?')
}
