package com.sanzenkai.mangatracker.ui.discovery

import com.sanzenkai.mangatracker.core.parser.api.ParsedSitePage
import com.sanzenkai.mangatracker.core.parser.api.SiteParseIssue
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.core.parser.engine.ManualSiteConfiguration
import com.sanzenkai.mangatracker.core.parser.engine.ManualChapterSelectorSuggestion
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelCandidate
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer

enum class PrivateSiteShortcut {
    BAKAI,
    MUNDO_HENTAI,
}

fun privateSiteShortcutForUrl(url: String): PrivateSiteShortcut? =
    when (DomainNormalizer.normalizedHostFromUrl(url)?.removePrefix("www.")) {
        "bakai.org" -> PrivateSiteShortcut.BAKAI
        "mundohentaioficial.com" -> PrivateSiteShortcut.MUNDO_HENTAI
        else -> null
    }

data class SiteDiscoveryUiState(
    val url: String = "",
    val saveInPrivateArea: Boolean = false,
    val isLoading: Boolean = false,
    val isDynamicRenderingPage: Boolean = false,
    val dynamicRenderingAttempted: Boolean = false,
    val dynamicContentRequiresForeground: Boolean = false,
    val isTestingConfiguration: Boolean = false,
    val isSavingConfiguration: Boolean = false,
    val isConfirmingParserModel: Boolean = false,
    val isRegisteringManga: Boolean = false,
    val sourceReplacementMangaId: String? = null,
    val sourceReplacementMangaTitle: String? = null,
    val sourceReplacementCompletedMangaId: String? = null,
    val similarMangaId: String? = null,
    val similarMangaTitle: String? = null,
    val result: SiteParseResult? = null,
    val parserModelCandidates: List<SiteParserModelCandidate> = emptyList(),
    val selectedParserModelId: String? = null,
    val isParserModelConfirmed: Boolean = false,
    val selectedParserModelName: String? = null,
    val manualConfiguration: ManualSiteConfiguration? = null,
    val isManualConfigurationVisible: Boolean = false,
    val isSelectingManualChapter: Boolean = false,
    val isAdvancedManualConfigurationVisible: Boolean = false,
    val manualChapterSelectorSuggestion: ManualChapterSelectorSuggestion? = null,
    val manualSelectionUrl: String? = null,
    val manualTestPassed: Boolean = false,
    val registeredMangaId: String? = null,
    val shouldPromptForNotificationPermission: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val previewPage: ParsedSitePage?
        get() = when (val parseResult = result) {
            is SiteParseResult.Success -> parseResult.page
            is SiteParseResult.RequiresConfiguration -> parseResult.preview
            is SiteParseResult.Failure, null -> null
        }

    val registrationCandidate: ParsedSitePage?
        get() {
            if (selectedParserModelId != null &&
                (!isParserModelConfirmed ||
                    parserModelCandidates.none { it.modelId == selectedParserModelId })
            ) {
                return null
            }
            if (parserModelCandidates.isNotEmpty() &&
                (selectedParserModelId == null || !isParserModelConfirmed)
            ) {
                return null
            }
            val page = previewPage ?: return null
            val canRegister = when (val parseResult = result) {
                is SiteParseResult.Success -> true
                is SiteParseResult.RequiresConfiguration ->
                    parseResult.issue == SiteParseIssue.INCOMPLETE_CHAPTER_LIST ||
                        (parseResult.issue == SiteParseIssue.UNSUPPORTED_DYNAMIC_CONTENT &&
                            page.currentChapter != null)
                is SiteParseResult.Failure, null -> false
            }
            if (!canRegister) return null

            val currentChapter = page.currentChapter
            return page.takeIf {
                !it.title.isNullOrBlank() &&
                    !it.seriesUrl.isNullOrBlank() &&
                    currentChapter != null &&
                    currentChapter.sourceKey.isNotBlank() &&
                    currentChapter.label.isNotBlank() &&
                    currentChapter.url.isNotBlank()
            }
        }
}
