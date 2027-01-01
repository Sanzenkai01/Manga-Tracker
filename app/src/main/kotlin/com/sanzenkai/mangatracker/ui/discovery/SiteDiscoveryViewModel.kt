package com.sanzenkai.mangatracker.ui.discovery

import android.database.sqlite.SQLiteException
import java.io.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.domain.model.SiteConfiguration
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaRegistrationResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceReplacementResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceUpdate
import com.sanzenkai.mangatracker.core.domain.model.MangaTitleSimilarity
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.ParsedChapter
import com.sanzenkai.mangatracker.core.parser.api.ParsedSitePage
import com.sanzenkai.mangatracker.core.parser.api.SiteParseIssue
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.core.parser.engine.DomainNormalizer
import com.sanzenkai.mangatracker.core.parser.engine.MANUAL_PARSER_ID
import com.sanzenkai.mangatracker.core.parser.engine.ManualConfigurationDecodeResult
import com.sanzenkai.mangatracker.core.parser.engine.ManualConfigurationValidator
import com.sanzenkai.mangatracker.core.parser.engine.ExtractionRule
import com.sanzenkai.mangatracker.core.parser.engine.ManualChapterSelectorSuggester
import com.sanzenkai.mangatracker.core.parser.engine.ManualSiteConfiguration
import com.sanzenkai.mangatracker.core.parser.engine.ManualSiteConfigurationCodec
import com.sanzenkai.mangatracker.core.parser.engine.SiteDiscoveryEngine
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelConfiguration
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelConfigurationCodec
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelConfigurationDecodeResult
import com.sanzenkai.mangatracker.core.parser.engine.SiteParserModelCandidate
import com.sanzenkai.mangatracker.monitoring.MonitoringScheduler
import com.sanzenkai.mangatracker.monitoring.NoOpMonitoringScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.URISyntaxException
import java.util.UUID

private const val MAX_DYNAMIC_HTML_CHARACTERS = 2 * 1024 * 1024

private data class DiscoveryAnalysis(
    val result: SiteParseResult?,
    val modelCandidates: List<SiteParserModelCandidate> = emptyList(),
    val selectedModelId: String? = null,
    val modelConfirmed: Boolean = false,
    val modelName: String? = null,
)

private fun sourceReplacementError(): String = localizedMessage(
    english = "The source could not be changed. Your saved manga and reading history were kept.",
    portugueseBrazilian = "Não foi possível trocar o site. O mangá salvo e o histórico de leitura foram preservados.",
)

private fun privateSiteAnalysisMessage(shortcut: PrivateSiteShortcut): String =
    when (shortcut) {
        PrivateSiteShortcut.BAKAI -> localizedMessage(
            english = "Bakai is tracked only through its official RSS feed in the private area. Page analysis is disabled.",
            portugueseBrazilian = "O Bakai é acompanhado somente pelo feed RSS oficial na Área privada. A análise de páginas está desativada.",
        )
        PrivateSiteShortcut.MUNDO_HENTAI -> localizedMessage(
            english = "Mundo Hentai is monitored only through its public RSS feed in the private area. General page analysis is disabled.",
            portugueseBrazilian = "O Mundo Hentai é acompanhado somente pelo feed RSS público na Área privada. A análise geral de páginas está desativada.",
        )
    }

private fun isSameSource(existingUrl: String?, candidateUrl: String): Boolean {
    if (existingUrl.isNullOrBlank()) return false
    val existingIdentity = sourceUrlIdentity(existingUrl) ?: return false
    return existingIdentity == sourceUrlIdentity(candidateUrl)
}

private fun sourceUrlIdentity(value: String): String? {
    return try {
        val uri = URI(value)
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val port = if (uri.port == -1) "" else ":${uri.port}"
        val path = uri.normalize().rawPath.orEmpty().trimEnd('/').ifEmpty { "/" }
        "$scheme://$host$port$path?${uri.rawQuery.orEmpty()}"
    } catch (_: URISyntaxException) {
        null
    }
}

class SiteDiscoveryViewModel(
    private val mangaRepository: MangaRepository,
    private val htmlFetcher: HtmlDocumentFetcher,
    private val discoveryEngine: SiteDiscoveryEngine,
    private val clock: () -> Long = System::currentTimeMillis,
    private val parserDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val monitoringScheduler: MonitoringScheduler = NoOpMonitoringScheduler,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SiteDiscoveryUiState())
    val uiState: StateFlow<SiteDiscoveryUiState> = _uiState.asStateFlow()
    private var currentDocument: ParserDocument? = null
    private var currentConfiguredParserId: String? = null
    private var analysisJob: Job? = null
    private var manualTestJob: Job? = null
    private var analysisRequestId = 0L
    private var manualTestRequestId = 0L

    fun onUrlChanged(url: String) {
        analysisRequestId += 1
        manualTestRequestId += 1
        analysisJob?.cancel()
        manualTestJob?.cancel()
        analysisJob = null
        manualTestJob = null
        val host = DomainNormalizer.normalizedHostFromUrl(url)
        val existingConfiguration = _uiState.value.manualConfiguration
            ?.takeIf { it.normalizedHost == host }
        _uiState.value = _uiState.value.copy(
            url = url,
            saveInPrivateArea = false,
            result = null,
            manualConfiguration = existingConfiguration,
            isManualConfigurationVisible = false,
            isSelectingManualChapter = false,
            isAdvancedManualConfigurationVisible = false,
            manualChapterSelectorSuggestion = null,
            manualSelectionUrl = null,
            manualTestPassed = false,
            registeredMangaId = null,
            sourceReplacementCompletedMangaId = null,
            similarMangaId = null,
            similarMangaTitle = null,
            shouldPromptForNotificationPermission = false,
            message = null,
            error = null,
            isLoading = false,
            isDynamicRenderingPage = false,
            dynamicRenderingAttempted = false,
            dynamicContentRequiresForeground = false,
            isTestingConfiguration = false,
            isConfirmingParserModel = false,
            parserModelCandidates = emptyList(),
            selectedParserModelId = null,
            isParserModelConfirmed = false,
            selectedParserModelName = null,
        )
        currentDocument = null
        currentConfiguredParserId = null
    }

    fun setSaveInPrivateArea(saveInPrivateArea: Boolean) {
        _uiState.value = _uiState.value.copy(saveInPrivateArea = saveInPrivateArea)
    }

    fun onManualConfigurationChanged(configuration: ManualSiteConfiguration) {
        val state = _uiState.value
        val hasModelCandidates = state.parserModelCandidates.isNotEmpty()
        manualTestRequestId += 1
        manualTestJob?.cancel()
        manualTestJob = null
        _uiState.value = _uiState.value.copy(
            result = if (hasModelCandidates) null else state.result,
            manualConfiguration = configuration,
            manualChapterSelectorSuggestion = state.manualChapterSelectorSuggestion
                ?.takeIf { it.selector == configuration.chapterListItemSelector },
            manualTestPassed = false,
            registeredMangaId = null,
            shouldPromptForNotificationPermission = false,
            message = null,
            error = null,
            isTestingConfiguration = false,
            parserModelCandidates = emptyList(),
            selectedParserModelId = null,
            isParserModelConfirmed = false,
            selectedParserModelName = null,
            isConfirmingParserModel = false,
        )
    }

    fun selectParserModel(modelId: String) {
        val state = _uiState.value
        val candidate = state.parserModelCandidates.firstOrNull { it.modelId == modelId }
            ?: return
        if (currentDocument == null) return
        _uiState.value = state.copy(
            result = SiteParseResult.Success(candidate.page),
            selectedParserModelId = candidate.modelId,
            selectedParserModelName = candidate.displayName,
            isParserModelConfirmed = false,
            message = null,
            error = null,
        )
    }

    fun confirmParserModel() {
        val state = _uiState.value
        val modelId = state.selectedParserModelId
        val candidate = state.parserModelCandidates.firstOrNull { it.modelId == modelId }
        val document = currentDocument
        val host = document?.let { DomainNormalizer.normalizedHostFromUrl(it.pageUrl) }
        if (modelId == null || candidate == null || document == null || host == null ||
            (state.result as? SiteParseResult.Success)?.page != candidate.page
        ) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    "Select and preview a valid parser model before confirming it.",
                    "Selecione e confira a prévia de um modelo válido antes de confirmá-lo.",
                ),
            )
            return
        }

        val requestId = analysisRequestId
        val now = clock()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isConfirmingParserModel = true,
                error = null,
                message = null,
            )
            try {
                mangaRepository.saveSiteConfiguration(
                    SiteConfiguration(
                        normalizedHost = host,
                        parserId = SiteParserModelConfigurationCodec.parserId(modelId),
                        formatVersion = SiteParserModelConfigurationCodec.FORMAT_VERSION,
                        configJson = SiteParserModelConfigurationCodec.encode(
                            SiteParserModelConfiguration(
                                normalizedHost = host,
                                modelId = modelId,
                            ),
                        ),
                        updatedAtEpochMillis = now,
                        validatedAtEpochMillis = now,
                    ),
                )
            } catch (_: SQLiteException) {
                if (requestId != analysisRequestId) return@launch
                _uiState.value = _uiState.value.copy(
                    isConfirmingParserModel = false,
                    error = localizedMessage(
                        "The parser model could not be saved for this domain.",
                        "Não foi possível salvar o modelo de parser para este domínio.",
                    ),
                )
                return@launch
            }
            if (requestId != analysisRequestId) return@launch
            _uiState.value = _uiState.value.copy(
                isConfirmingParserModel = false,
                isParserModelConfirmed = true,
                message = localizedMessage(
                    "The ${candidate.displayName} model was saved for $host.",
                    "O modelo ${candidate.displayName} foi salvo para $host.",
                ),
                error = null,
            )
        }
    }

    private fun SiteParseResult?.hasNoChapterList(): Boolean = when (this) {
        is SiteParseResult.Success -> page.chapters.isEmpty()
        is SiteParseResult.RequiresConfiguration -> preview?.chapters.isNullOrEmpty()
        is SiteParseResult.Failure, null -> false
    }

    fun onManualConfigurationVisibilityChanged(visible: Boolean) {
        _uiState.value = _uiState.value.copy(
            isManualConfigurationVisible = visible,
            isSelectingManualChapter = false,
            isAdvancedManualConfigurationVisible = false,
            manualChapterSelectorSuggestion = null,
            manualSelectionUrl = null,
            error = null,
        )
    }

    fun onAdvancedManualConfigurationVisibilityChanged(visible: Boolean) {
        _uiState.value = _uiState.value.copy(
            isAdvancedManualConfigurationVisible = visible,
        )
    }

    fun startManualChapterSelection() {
        val document = currentDocument
        if (document == null) {
            _uiState.value = _uiState.value.copy(
                error = localizedMessage(
                    "Analyze the page before selecting a chapter.",
                    "Analise a página antes de selecionar um capítulo.",
                ),
            )
            return
        }
        val host = DomainNormalizer.normalizedHostFromUrl(document.pageUrl)
        val seriesUrl = _uiState.value.previewPage?.seriesUrl
            ?.takeIf { DomainNormalizer.normalizedHostFromUrl(it) == host }
            ?: document.pageUrl
        _uiState.value = _uiState.value.copy(
            isManualConfigurationVisible = true,
            isSelectingManualChapter = true,
            isAdvancedManualConfigurationVisible = false,
            manualChapterSelectorSuggestion = null,
            manualSelectionUrl = seriesUrl,
            manualTestPassed = false,
            error = null,
            message = null,
        )
    }

    fun cancelManualChapterSelection() {
        _uiState.value = _uiState.value.copy(
            isSelectingManualChapter = false,
            manualSelectionUrl = null,
        )
    }

    fun onManualChapterLinkSelected(
        chapterUrl: String,
        pageUrl: String,
        html: String,
    ) {
        val state = _uiState.value
        val expectedHost = DomainNormalizer.normalizedHostFromUrl(state.url)
        if (expectedHost == null ||
            DomainNormalizer.normalizedHostFromUrl(pageUrl) != expectedHost ||
            DomainNormalizer.normalizedHostFromUrl(chapterUrl) != expectedHost ||
            html.isBlank() || html.length > MAX_DYNAMIC_HTML_CHARACTERS
        ) {
            _uiState.value = state.copy(
                isSelectingManualChapter = false,
                manualSelectionUrl = null,
                error = localizedMessage(
                    "The selected chapter or page was not on the analyzed site.",
                    "O capítulo ou a página selecionada não pertence ao site analisado.",
                ),
            )
            return
        }
        val document = ParserDocument(
            pageUrl = pageUrl,
            requestedUrl = state.url,
            contentType = "text/html",
            html = html,
        )
        currentDocument = document
        val requestId = ++manualTestRequestId
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                isSelectingManualChapter = false,
                manualSelectionUrl = null,
                manualChapterSelectorSuggestion = null,
                manualTestPassed = false,
                error = null,
            )
            val suggestion = withContext(parserDispatcher) {
                ManualChapterSelectorSuggester.suggest(document, chapterUrl)
            }
            if (requestId != manualTestRequestId || currentDocument !== document) return@launch
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                manualChapterSelectorSuggestion = suggestion,
                error = if (suggestion == null) {
                    localizedMessage(
                        "Could not identify at least three consistent chapter rows around that link. Try another chapter or use advanced CSS.",
                        "Não foi possível identificar pelo menos três linhas de capítulos coerentes a partir desse link. Tente outro capítulo ou use o CSS avançado.",
                    )
                } else {
                    null
                },
            )
        }
    }

    fun useManualChapterSelector() {
        val state = _uiState.value
        val suggestion = state.manualChapterSelectorSuggestion
        val configuration = state.manualConfiguration
        if (suggestion == null || configuration == null) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    "Select a chapter and review the detected list before using it.",
                    "Selecione um capítulo e confira a lista encontrada antes de usá-la.",
                ),
            )
            return
        }
        val updatedConfiguration = configuration.copy(
            titleRule = configuration.titleRule.takeIf { it.selector.isNotBlank() }
                ?: suggestion.titleRule
                ?: configuration.titleRule,
            coverRule = configuration.coverRule.takeIf { it.selector.isNotBlank() }
                ?: suggestion.coverRule
                ?: configuration.coverRule,
            seriesUrlRule = configuration.seriesUrlRule.takeIf { it.selector.isNotBlank() }
                ?: suggestion.seriesUrlRule
                ?: configuration.seriesUrlRule,
            chapterNumberRule = ExtractionRule(selector = "a"),
            chapterLinkRule = ExtractionRule(selector = "a", attribute = "href"),
            chapterListItemSelector = suggestion.selector,
        )
        onManualConfigurationChanged(updatedConfiguration)
        testManualConfiguration()
    }

    fun retryDynamicRendering() {
        if (currentDocument == null || _uiState.value.isDynamicRenderingPage) return
        _uiState.value = _uiState.value.copy(
            isDynamicRenderingPage = true,
            dynamicRenderingAttempted = false,
            error = null,
        )
    }

    fun cancelDynamicRendering() {
        _uiState.value = _uiState.value.copy(
            isDynamicRenderingPage = false,
            dynamicRenderingAttempted = true,
        )
    }

    fun onDynamicPageRendered(pageUrl: String, html: String) {
        val state = _uiState.value
        val privateShortcut = privateSiteShortcutForUrl(state.url)
        if (privateShortcut != null) {
            _uiState.value = state.copy(
                isLoading = false,
                isDynamicRenderingPage = false,
                dynamicRenderingAttempted = true,
                result = null,
                error = privateSiteAnalysisMessage(privateShortcut),
            )
            return
        }
        val expectedHost = DomainNormalizer.normalizedHostFromUrl(state.url)
        val renderedHost = DomainNormalizer.normalizedHostFromUrl(pageUrl)
        if (expectedHost == null || renderedHost != expectedHost ||
            html.isBlank() || html.length > MAX_DYNAMIC_HTML_CHARACTERS
        ) {
            onDynamicPageRenderFailed()
            return
        }

        val document = ParserDocument(
            pageUrl = pageUrl,
            requestedUrl = state.url,
            contentType = "text/html",
            html = html,
        )
        currentDocument = document
        val requestId = analysisRequestId
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                isDynamicRenderingPage = false,
                dynamicRenderingAttempted = true,
                dynamicContentRequiresForeground = true,
                error = null,
            )
            val manualConfiguration = state.manualConfiguration
                ?.takeIf { it.normalizedHost == expectedHost }
            val configuredParserId = currentConfiguredParserId
            val modelId = configuredParserId
                ?.let(SiteParserModelConfigurationCodec::modelId)
            val analysis = withContext(parserDispatcher) {
                when {
                    configuredParserId == MANUAL_PARSER_ID &&
                        manualConfiguration != null -> DiscoveryAnalysis(
                        result = discoveryEngine.discover(
                            document = document,
                            manualConfiguration = manualConfiguration,
                        ),
                    )
                    modelId != null -> DiscoveryAnalysis(
                        result = discoveryEngine.discover(
                            document = document,
                            selectedModelId = modelId,
                        ),
                        modelCandidates = discoveryEngine.modelCandidates(document)
                            .filter { it.modelId == modelId },
                        selectedModelId = modelId,
                        modelConfirmed = true,
                        modelName = discoveryEngine.modelDisplayName(modelId),
                    )
                    discoveryEngine.hasSiteSpecificParserMatch(document) ->
                        DiscoveryAnalysis(result = discoveryEngine.discover(document))
                    else -> {
                        val candidates = discoveryEngine.modelCandidates(document)
                        if (candidates.isNotEmpty()) {
                            DiscoveryAnalysis(result = null, modelCandidates = candidates)
                        } else {
                            val fallback = discoveryEngine.discover(document)
                            val cautiousResult = if (fallback is SiteParseResult.Success) {
                                SiteParseResult.RequiresConfiguration(
                                    reason = localizedMessage(
                                        "The rendered page did not validate a reusable parser model. Configure this domain manually.",
                                        "A página renderizada não validou um modelo de parser reutilizável. Configure este domínio manualmente.",
                                    ),
                                    preview = fallback.page,
                                    issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
                                )
                            } else {
                                fallback
                            }
                            DiscoveryAnalysis(result = cautiousResult)
                        }
                    }
                }
            }
            if (requestId != analysisRequestId || currentDocument !== document) return@launch
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                isDynamicRenderingPage = false,
                dynamicRenderingAttempted = true,
                dynamicContentRequiresForeground = true,
                result = analysis.result,
                parserModelCandidates = analysis.modelCandidates,
                selectedParserModelId = analysis.selectedModelId,
                isParserModelConfirmed = analysis.modelConfirmed,
                selectedParserModelName = analysis.modelName,
                isManualConfigurationVisible = false,
                manualTestPassed = false,
                registeredMangaId = null,
                error = null,
                message = analysis.result?.let { registrationFallbackMessage(state.url, it) },
            )
        }
    }

    fun onDynamicPageRenderFailed() {
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            isDynamicRenderingPage = false,
            isSelectingManualChapter = false,
            manualSelectionUrl = null,
            dynamicRenderingAttempted = true,
            error = localizedMessage(
                "The isolated browser could not finish rendering this page. Automatic background checks do not execute JavaScript.",
                "O navegador isolado não conseguiu terminar de carregar esta página. As buscas automáticas em segundo plano não executam JavaScript.",
            ),
        )
    }

    fun registerManga() {
        registerManga(skipSimilarTitleCheck = false)
    }

    fun addSimilarTitleAsNewManga() {
        val current = _uiState.value
        _uiState.value = current.copy(similarMangaId = null, similarMangaTitle = null)
        registerManga(skipSimilarTitleCheck = true)
    }

    fun dismissSimilarTitleWarning() {
        _uiState.value = _uiState.value.copy(
            similarMangaId = null,
            similarMangaTitle = null,
        )
    }

    fun replaceSimilarTitleMangaSource() {
        val current = _uiState.value
        val similarMangaId = current.similarMangaId ?: return
        _uiState.value = current.copy(
            sourceReplacementMangaId = similarMangaId,
            sourceReplacementMangaTitle = current.similarMangaTitle,
            similarMangaId = null,
            similarMangaTitle = null,
        )
        replaceMangaSource()
    }

    private fun registerManga(skipSimilarTitleCheck: Boolean) {
        val state = _uiState.value
        val document = currentDocument
        val page = state.registrationCandidate
        if (document == null || page == null) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    english = "The page must provide the manga title, series page, and current chapter before it can be added.",
                    portugueseBrazilian = "A página precisa informar o título do mangá, a página da série e o capítulo atual para poder ser adicionada.",
                ),
            )
            return
        }
        val title = page.title?.trim()?.takeIf(String::isNotEmpty)
        val seriesUrl = page.seriesUrl?.trim()?.takeIf(String::isNotEmpty)
        val currentChapter = page.currentChapter
        if (title == null || seriesUrl == null || currentChapter == null) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    english = "Identify the title, series page, and current chapter before adding this manga.",
                    portugueseBrazilian = "Identifique o título, a página da série e o capítulo atual antes de adicionar este mangá.",
                ),
            )
            return
        }

        val normalizedHost = DomainNormalizer.normalizedHostFromUrl(document.pageUrl)
        if (normalizedHost == null) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    english = "The resolved page does not have a valid public domain.",
                    portugueseBrazilian = "A página resolvida não possui um domínio público válido.",
                ),
            )
            return
        }
        val chapterSelection = selectRegistrationChapters(state.url, page)
        val chapters = chapterSelection.chapters.map { it.toDiscoveredChapter() }
        if (chapters.isEmpty()) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    english = "The current chapter could not be identified from this link.",
                    portugueseBrazilian = "Não foi possível identificar o capítulo atual neste link.",
                ),
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isRegisteringManga = true,
                registeredMangaId = null,
                shouldPromptForNotificationPermission = false,
                error = null,
                message = null,
            )
            val now = clock()
            val configuration = state.manualConfiguration
                ?.takeIf { state.manualTestPassed && it.normalizedHost == normalizedHost }
            val monitoringEnabled = !state.saveInPrivateArea &&
                !state.dynamicContentRequiresForeground &&
                    (state.result as? SiteParseResult.RequiresConfiguration)?.issue !=
                    SiteParseIssue.UNSUPPORTED_DYNAMIC_CONTENT
            var registeredMangaId: String? = null
            try {
                if (!skipSimilarTitleCheck &&
                    !state.saveInPrivateArea &&
                    state.sourceReplacementMangaId == null
                ) {
                    val similarManga = mangaRepository.observeLibrary().first()
                        .firstOrNull { existing ->
                            !isSameSource(existing.siteConfigurationUrl, seriesUrl) &&
                                !isSameSource(
                                    existing.siteConfigurationUrl,
                                    chapterSelection.entryChapter.url,
                                ) &&
                                MangaTitleSimilarity.areSimilar(existing.title, title)
                        }
                    if (similarManga != null) {
                        _uiState.value = _uiState.value.copy(
                            isRegisteringManga = false,
                            similarMangaId = similarManga.id,
                            similarMangaTitle = similarManga.title,
                        )
                        return@launch
                    }
                }
                if (configuration != null) {
                    mangaRepository.saveSiteConfiguration(
                        SiteConfiguration(
                            normalizedHost = configuration.normalizedHost,
                            parserId = MANUAL_PARSER_ID,
                            formatVersion = CONFIGURATION_FORMAT_VERSION,
                            configJson = ManualSiteConfigurationCodec.encode(configuration),
                            updatedAtEpochMillis = now,
                            validatedAtEpochMillis = now,
                        ),
                    )
                }
                val registration = mangaRepository.registerManga(
                    manga = Manga(
                        id = idGenerator(),
                        title = title,
                        originalCoverUrl = page.originalCoverUrl,
                        seriesUrl = seriesUrl,
                        entryChapterUrl = chapterSelection.entryChapter.url,
                        normalizedDomain = normalizedHost,
                        createdAtEpochMillis = now,
                        updatedAtEpochMillis = now,
                        isSecret = state.saveInPrivateArea,
                    ),
                    initialChapters = chapters,
                    detectedAtEpochMillis = now,
                    monitoringEnabled = monitoringEnabled,
                )
                val registeredId = when (registration) {
                    is MangaRegistrationResult.Added -> registration.mangaId
                    is MangaRegistrationResult.AlreadyTracked -> registration.mangaId
                }
                if (state.saveInPrivateArea) {
                    monitoringScheduler.cancelAutomaticMangaCheck(registeredId)
                }
                when (registration) {
                    is MangaRegistrationResult.Added -> {
                        registeredMangaId = registration.mangaId
                        if (monitoringEnabled) {
                            monitoringScheduler.enqueueAutomaticMangaCheck(registration.mangaId)
                        }
                        _uiState.value = _uiState.value.copy(
                            isRegisteringManga = false,
                            registeredMangaId = registration.mangaId,
                            shouldPromptForNotificationPermission = monitoringEnabled,
                            message = withRegistrationFallbackNotice(
                                successMessage = if (registration.chapterCount == 1) {
                                    localizedMessage(
                                        english = "Manga added with 1 chapter.",
                                        portugueseBrazilian = "Mangá adicionado com 1 capítulo.",
                                    )
                                } else {
                                    localizedMessage(
                                        english = "Manga added with ${registration.chapterCount} chapters.",
                                        portugueseBrazilian = "Mangá adicionado com ${registration.chapterCount} capítulos.",
                                    )
                                },
                                chapterSelection = chapterSelection,
                            ),
                        )
                    }
                    is MangaRegistrationResult.AlreadyTracked -> {
                        _uiState.value = _uiState.value.copy(
                            isRegisteringManga = false,
                            registeredMangaId = registration.mangaId,
                            shouldPromptForNotificationPermission = false,
                            message = withRegistrationFallbackNotice(
                                successMessage = localizedMessage(
                                    english = "This manga is already in your library.",
                                    portugueseBrazilian = "Este mangá já está na sua biblioteca.",
                                ),
                                chapterSelection = chapterSelection,
                            ),
                        )
                    }
                }
            } catch (error: SQLiteException) {
                _uiState.value = _uiState.value.copy(
                    isRegisteringManga = false,
                    error = localizedMessage(
                        english = "The manga could not be saved to the local library.",
                        portugueseBrazilian = "Não foi possível salvar o mangá na biblioteca local.",
                    ),
                )
            } catch (error: IOException) {
                _uiState.value = _uiState.value.copy(
                    isRegisteringManga = false,
                    registeredMangaId = registeredMangaId,
                    shouldPromptForNotificationPermission = registeredMangaId != null && monitoringEnabled,
                    error = if (registeredMangaId == null) {
                        localizedMessage(
                            english = "The manga could not be saved to the local library.",
                            portugueseBrazilian = "Não foi possível salvar o mangá na biblioteca local.",
                        )
                    } else {
                        localizedMessage(
                            english = "The manga was saved, but its automatic checks could not be scheduled.",
                            portugueseBrazilian = "O mangá foi salvo, mas não foi possível agendar as buscas automáticas.",
                        )
                    },
                )
            } catch (error: IllegalStateException) {
                _uiState.value = _uiState.value.copy(
                    isRegisteringManga = false,
                    registeredMangaId = registeredMangaId,
                    shouldPromptForNotificationPermission = registeredMangaId != null && monitoringEnabled,
                    error = if (registeredMangaId == null) {
                        localizedMessage(
                            english = "The manga could not be saved to the local library.",
                            portugueseBrazilian = "Não foi possível salvar o mangá na biblioteca local.",
                        )
                    } else {
                        localizedMessage(
                            english = "The manga was saved, but its automatic checks could not be scheduled.",
                            portugueseBrazilian = "O mangá foi salvo, mas não foi possível agendar as buscas automáticas.",
                        )
                    },
                )
            }
        }
    }

    fun prepareSourceReplacement(mangaId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(saveInPrivateArea = false)
            try {
                val manga = mangaRepository.observeManga(mangaId).first()
                if (manga == null) {
                    _uiState.value = _uiState.value.copy(
                        error = localizedMessage(
                            english = "This manga is no longer in your library.",
                            portugueseBrazilian = "Este mangá não está mais na sua biblioteca.",
                        ),
                    )
                    return@launch
                }
                _uiState.value = _uiState.value.copy(
                    sourceReplacementMangaId = mangaId,
                    sourceReplacementMangaTitle = manga.title,
                    sourceReplacementCompletedMangaId = null,
                    message = localizedMessage(
                        english = "Preview the new source. Existing reading progress and cover will be kept.",
                        portugueseBrazilian = "Confira a prévia da nova fonte. O progresso de leitura e a capa serão mantidos.",
                    ),
                    error = null,
                )
            } catch (_: SQLiteException) {
                _uiState.value = _uiState.value.copy(
                    error = localizedMessage(
                        english = "The manga could not be loaded.",
                        portugueseBrazilian = "Não foi possível carregar o mangá.",
                    ),
                )
            }
        }
    }

    fun replaceMangaSource() {
        val state = _uiState.value
        val mangaId = state.sourceReplacementMangaId
        val document = currentDocument
        val page = state.registrationCandidate
        if (mangaId == null || document == null || page == null) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    english = "Analyze a valid manga or chapter link before replacing the source.",
                    portugueseBrazilian = "Analise um link válido de mangá ou capítulo antes de trocar o site.",
                ),
            )
            return
        }
        val normalizedHost = DomainNormalizer.normalizedHostFromUrl(document.pageUrl)
        val seriesUrl = page.seriesUrl?.trim()?.takeIf(String::isNotEmpty)
        val currentChapter = page.currentChapter
        if (normalizedHost == null || seriesUrl == null || currentChapter == null) {
            _uiState.value = state.copy(
                error = localizedMessage(
                    english = "The new site did not provide a valid series and chapter.",
                    portugueseBrazilian = "O novo site não informou uma série e um capítulo válidos.",
                ),
            )
            return
        }
        val sourceChapters = (page.chapters + currentChapter)
            .distinctBy { it.sourceKey }
            .map { it.toDiscoveredChapter() }
        val snapshot = when {
            page.isChapterListComplete -> ValidatedChapterSnapshot.fromParserSuccess(
                chapters = sourceChapters,
                isComplete = true,
            )
            page.isLatestChapterKnown -> ValidatedChapterSnapshot.fromVerifiedLatestChapterWindow(
                chapters = sourceChapters,
                isLatestChapterKnown = true,
            )
            else -> {
                _uiState.value = state.copy(
                    error = localizedMessage(
                        english = "The chapter list is not complete or recent enough to safely replace the source.",
                        portugueseBrazilian = "A lista de capítulos não está completa nem recente o bastante para trocar o site com segurança.",
                    ),
                )
                return
            }
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isRegisteringManga = true,
                sourceReplacementCompletedMangaId = null,
                error = null,
                message = null,
            )
            try {
                when (
                    mangaRepository.replaceMangaSource(
                        mangaId = mangaId,
                        source = MangaSourceUpdate(
                            normalizedDomain = normalizedHost,
                            seriesUrl = seriesUrl,
                            entryChapterUrl = currentChapter.url,
                        ),
                        snapshot = snapshot,
                        detectedAtEpochMillis = clock(),
                    )
                ) {
                    MangaSourceReplacementResult.REPLACED -> {
                        _uiState.value = _uiState.value.copy(
                            isRegisteringManga = false,
                            sourceReplacementCompletedMangaId = mangaId,
                            message = localizedMessage(
                                english = "The site was changed. Existing chapters were not notified again.",
                                portugueseBrazilian = "O site foi alterado. Os capítulos existentes não foram avisados novamente.",
                            ),
                        )
                    }
                    MangaSourceReplacementResult.MANGA_NOT_FOUND -> {
                        _uiState.value = _uiState.value.copy(
                            isRegisteringManga = false,
                            error = localizedMessage(
                                english = "This manga is no longer in your library.",
                                portugueseBrazilian = "Este mangá não está mais na sua biblioteca.",
                            ),
                        )
                    }
                    MangaSourceReplacementResult.SOURCE_ALREADY_TRACKED -> {
                        _uiState.value = _uiState.value.copy(
                            isRegisteringManga = false,
                            error = localizedMessage(
                                english = "That site is already being tracked as another manga.",
                                portugueseBrazilian = "Esse site já está cadastrado como outro mangá.",
                            ),
                        )
                    }
                }
            } catch (_: SQLiteException) {
                _uiState.value = _uiState.value.copy(
                    isRegisteringManga = false,
                    error = sourceReplacementError(),
                )
            } catch (_: IllegalStateException) {
                _uiState.value = _uiState.value.copy(
                    isRegisteringManga = false,
                    error = sourceReplacementError(),
                )
            } catch (_: IllegalArgumentException) {
                _uiState.value = _uiState.value.copy(
                    isRegisteringManga = false,
                    error = localizedMessage(
                        english = "The chapter list could not be safely reconciled. Your saved manga and reading history were kept.",
                        portugueseBrazilian = "Não foi possível reconciliar a lista de capítulos com segurança. O mangá salvo e o histórico de leitura foram preservados.",
                    ),
                )
            }
        }
    }

    fun analyzePage() {
        analysisJob?.cancel()
        manualTestJob?.cancel()
        manualTestRequestId += 1
        val requestId = ++analysisRequestId
        val inputUrl = _uiState.value.url.trim()
        val normalizedHost = DomainNormalizer.normalizedHostFromUrl(inputUrl)
        if (normalizedHost == null) {
            _uiState.value = _uiState.value.copy(
                error = localizedMessage(
                    english = "Enter a valid public HTTP or HTTPS URL without embedded credentials.",
                    portugueseBrazilian = "Informe uma URL pública válida, HTTP ou HTTPS, sem credenciais incorporadas.",
                ),
                result = null,
                isLoading = false,
                isTestingConfiguration = false,
                parserModelCandidates = emptyList(),
                selectedParserModelId = null,
                isParserModelConfirmed = false,
                selectedParserModelName = null,
                isConfirmingParserModel = false,
                isDynamicRenderingPage = false,
                dynamicRenderingAttempted = false,
                dynamicContentRequiresForeground = false,
            )
            currentDocument = null
            currentConfiguredParserId = null
            return
        }
        val privateShortcut = privateSiteShortcutForUrl(inputUrl)
        if (privateShortcut != null) {
            currentDocument = null
            currentConfiguredParserId = null
            _uiState.value = _uiState.value.copy(
                result = null,
                isLoading = false,
                isDynamicRenderingPage = false,
                dynamicRenderingAttempted = false,
                dynamicContentRequiresForeground = false,
                error = privateSiteAnalysisMessage(privateShortcut),
            )
            return
        }

        analysisJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                result = null,
                manualTestPassed = false,
                isTestingConfiguration = false,
                parserModelCandidates = emptyList(),
                selectedParserModelId = null,
                isParserModelConfirmed = false,
                selectedParserModelName = null,
                isConfirmingParserModel = false,
                message = null,
                error = null,
                isDynamicRenderingPage = false,
                dynamicRenderingAttempted = false,
                dynamicContentRequiresForeground = false,
            )
            when (val fetched = htmlFetcher.fetch(inputUrl)) {
                is HtmlFetchResult.Failure -> {
                    if (requestId != analysisRequestId) return@launch
                    currentDocument = null
                    currentConfiguredParserId = null
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        manualConfiguration = _uiState.value.manualConfiguration
                            ?.takeIf { it.normalizedHost == normalizedHost }
                            ?: ManualSiteConfiguration.empty(normalizedHost),
                        isManualConfigurationVisible = false,
                        parserModelCandidates = emptyList(),
                        selectedParserModelId = null,
                        isParserModelConfirmed = false,
                        selectedParserModelName = null,
                        isConfirmingParserModel = false,
                        error = fetched.reason,
                    )
                }
                is HtmlFetchResult.Success -> {
                    if (requestId != analysisRequestId) return@launch
                    currentDocument = fetched.document
                    val savedConfiguration = try {
                        mangaRepository.getSiteConfiguration(normalizedHost)
                    } catch (error: SQLiteException) {
                        if (requestId != analysisRequestId) return@launch
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = localizedMessage(
                                english = "The site's local configuration could not be loaded.",
                                portugueseBrazilian = "Não foi possível carregar a configuração local do site.",
                            ),
                        )
                        return@launch
                    }
                    currentConfiguredParserId = savedConfiguration?.parserId
                    val manualConfiguration = decodeSavedConfiguration(savedConfiguration, normalizedHost)
                        ?: ManualSiteConfiguration.empty(normalizedHost)
                    val savedConfigurationWasManual =
                        savedConfiguration?.parserId == MANUAL_PARSER_ID
                    val savedModelId =
                        savedConfiguration?.parserId?.let(SiteParserModelConfigurationCodec::modelId)
                    val savedModelConfiguration = if (savedModelId == null) {
                        null
                    } else {
                        if (savedConfiguration?.formatVersion !=
                            SiteParserModelConfigurationCodec.FORMAT_VERSION
                        ) {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = localizedMessage(
                                    "The saved parser model uses an unsupported format.",
                                    "O modelo de parser salvo usa um formato incompatível.",
                                ),
                            )
                            return@launch
                        }
                        when (
                            val decoded = SiteParserModelConfigurationCodec.decode(
                                requireNotNull(savedConfiguration).configJson,
                            )
                        ) {
                            is SiteParserModelConfigurationDecodeResult.Failure -> {
                                _uiState.value = _uiState.value.copy(
                                    isLoading = false,
                                    error = decoded.reason,
                                )
                                return@launch
                            }
                            is SiteParserModelConfigurationDecodeResult.Success -> {
                                decoded.configuration.takeIf {
                                    it.normalizedHost == normalizedHost &&
                                        it.modelId == savedModelId
                                } ?: run {
                                    _uiState.value = _uiState.value.copy(
                                        isLoading = false,
                                        error = localizedMessage(
                                            "The saved parser model does not match this domain.",
                                            "O modelo de parser salvo não corresponde a este domínio.",
                                        ),
                                    )
                                    return@launch
                                }
                            }
                        }
                    }
                    val analysis = withContext(parserDispatcher) {
                        when {
                            savedConfigurationWasManual -> DiscoveryAnalysis(
                                result = discoveryEngine.discover(
                                    document = fetched.document,
                                    manualConfiguration = manualConfiguration,
                                ),
                            )
                            savedModelConfiguration != null -> DiscoveryAnalysis(
                                result = discoveryEngine.discover(
                                    document = fetched.document,
                                    selectedModelId = savedModelConfiguration.modelId,
                                ),
                                modelCandidates = discoveryEngine.modelCandidates(fetched.document)
                                    .filter { it.modelId == savedModelConfiguration.modelId },
                                selectedModelId = savedModelConfiguration.modelId,
                                modelConfirmed = true,
                                modelName = discoveryEngine.modelDisplayName(
                                    savedModelConfiguration.modelId,
                                ),
                            )
                            discoveryEngine.hasSiteSpecificParserMatch(fetched.document) ->
                                DiscoveryAnalysis(
                                    result = discoveryEngine.discover(document = fetched.document),
                                )
                            else -> {
                                val candidates = discoveryEngine.modelCandidates(fetched.document)
                                if (candidates.isNotEmpty()) {
                                    DiscoveryAnalysis(
                                        result = null,
                                        modelCandidates = candidates,
                                    )
                                } else {
                                    val fallback = discoveryEngine.discover(fetched.document)
                                    val cautiousResult =
                                        if (fallback is SiteParseResult.Success) {
                                            SiteParseResult.RequiresConfiguration(
                                                reason = localizedMessage(
                                                    "No reusable parser model passed validation. Configure this domain manually.",
                                                    "Nenhum modelo de parser reutilizável passou pela validação. Configure este domínio manualmente.",
                                                ),
                                                preview = fallback.page,
                                                issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
                                            )
                                        } else {
                                            fallback
                                        }
                                    DiscoveryAnalysis(result = cautiousResult)
                                }
                            }
                        }
                    }
                    if (requestId != analysisRequestId) return@launch
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        result = analysis.result,
                        manualConfiguration = manualConfiguration,
                        isManualConfigurationVisible = false,
                        parserModelCandidates = analysis.modelCandidates,
                        selectedParserModelId = analysis.selectedModelId,
                        isParserModelConfirmed = analysis.modelConfirmed,
                        selectedParserModelName = analysis.modelName,
                        isConfirmingParserModel = false,
                        message = analysis.result?.let {
                            registrationFallbackMessage(inputUrl, it)
                        },
                        isDynamicRenderingPage = analysis.result.hasNoChapterList(),
                        dynamicRenderingAttempted = false,
                        dynamicContentRequiresForeground = false,
                    )
                }
            }
        }
    }

    fun testManualConfiguration() {
        val configuration = _uiState.value.manualConfiguration
        val document = currentDocument
        if (configuration == null || document == null) {
            _uiState.value = _uiState.value.copy(
                error = localizedMessage(
                    english = "Analyze a page before testing a manual configuration.",
                    portugueseBrazilian = "Analise uma página antes de testar uma configuração manual.",
                ),
                manualTestPassed = false,
            )
            return
        }
        val validationErrors = ManualConfigurationValidator.validate(configuration)
        if (validationErrors.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                error = validationErrors.joinToString(" "),
                manualTestPassed = false,
            )
            return
        }

        manualTestJob?.cancel()
        val requestId = ++manualTestRequestId
        manualTestJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isTestingConfiguration = true,
                manualTestPassed = false,
                error = null,
                message = null,
            )
            val result = withContext(parserDispatcher) {
                discoveryEngine.discover(document, manualConfiguration = configuration)
            }
            if (requestId != manualTestRequestId ||
                document !== currentDocument ||
                configuration != _uiState.value.manualConfiguration
            ) {
                return@launch
            }
            val successfulPage = (result as? SiteParseResult.Success)?.page
            val configurationMessage = when {
                successfulPage == null -> null
                !successfulPage.isChapterListComplete ->
                    localizedMessage(
                        english = "Configured fields were found. Add and test a chapter-list selector before treating the result as complete.",
                        portugueseBrazilian = "Os campos configurados foram encontrados. Adicione e teste um seletor da lista de capítulos antes de considerar o resultado completo.",
                    )
                else -> localizedMessage(
                    english = "Configuration passed with a complete chapter list.",
                    portugueseBrazilian = "Configuração aprovada com uma lista completa de capítulos.",
                )
            }
            val registrationWarning = registrationFallbackMessage(_uiState.value.url, result)
            _uiState.value = _uiState.value.copy(
                isTestingConfiguration = false,
                result = result,
                manualTestPassed = successfulPage != null,
                message = listOfNotNull(configurationMessage, registrationWarning)
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(separator = "\n"),
                error = if (result is SiteParseResult.Failure) result.reason else null,
            )
        }
    }

    fun saveManualConfiguration() {
        val configuration = _uiState.value.manualConfiguration
        if (configuration == null || !_uiState.value.manualTestPassed) {
            _uiState.value = _uiState.value.copy(
                error = localizedMessage(
                    english = "Test the current configuration successfully before saving it.",
                    portugueseBrazilian = "Teste a configuração atual com sucesso antes de salvá-la.",
                ),
            )
            return
        }
        val errors = ManualConfigurationValidator.validate(configuration)
        if (errors.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(error = errors.joinToString(" "))
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingConfiguration = true, error = null)
            val now = clock()
            try {
                mangaRepository.saveSiteConfiguration(
                    SiteConfiguration(
                        normalizedHost = configuration.normalizedHost,
                        parserId = MANUAL_PARSER_ID,
                        formatVersion = CONFIGURATION_FORMAT_VERSION,
                        configJson = ManualSiteConfigurationCodec.encode(configuration),
                        updatedAtEpochMillis = now,
                        validatedAtEpochMillis = now,
                    ),
                )
            } catch (error: SQLiteException) {
                _uiState.value = _uiState.value.copy(
                    isSavingConfiguration = false,
                    error = localizedMessage(
                        english = "The site's local configuration could not be saved.",
                        portugueseBrazilian = "Não foi possível salvar a configuração local do site.",
                    ),
                )
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                isSavingConfiguration = false,
                message = localizedMessage(
                    english = "Configuration saved for ${configuration.normalizedHost}.",
                    portugueseBrazilian = "Configuração salva para ${configuration.normalizedHost}.",
                ),
                error = null,
            )
        }
    }

    private fun decodeSavedConfiguration(
        saved: SiteConfiguration?,
        expectedHost: String,
    ): ManualSiteConfiguration? {
        if (saved == null ||
            saved.parserId != MANUAL_PARSER_ID ||
            saved.formatVersion != CONFIGURATION_FORMAT_VERSION
        ) {
            return null
        }
        return when (val decoded = ManualSiteConfigurationCodec.decode(saved.configJson)) {
            is ManualConfigurationDecodeResult.Failure -> {
                _uiState.value = _uiState.value.copy(
                    error = localizedMessage(
                        english = "The saved configuration for $expectedHost could not be loaded: ${decoded.reason}",
                        portugueseBrazilian = "Não foi possível carregar a configuração salva para $expectedHost: ${decoded.reason}",
                    ),
                    isManualConfigurationVisible = true,
                )
                null
            }
            is ManualConfigurationDecodeResult.Success -> {
                if (decoded.configuration.normalizedHost == expectedHost) {
                    decoded.configuration
                } else {
                    _uiState.value = _uiState.value.copy(
                        error = localizedMessage(
                            english = "The saved configuration's domain does not match the analyzed page.",
                            portugueseBrazilian = "O domínio da configuração salva não corresponde à página analisada.",
                        ),
                        isManualConfigurationVisible = true,
                    )
                    null
                }
            }
        }
    }

    private fun registrationFallbackMessage(
        inputUrl: String,
        result: SiteParseResult,
    ): String? {
        val candidate = SiteDiscoveryUiState(
            url = inputUrl,
            result = result,
        ).registrationCandidate ?: return null
        return latestWindowFallbackMessage()
            .takeIf { selectRegistrationChapters(inputUrl, candidate).usedLatestFallback }
    }

    private fun selectRegistrationChapters(
        inputUrl: String,
        page: ParsedSitePage,
    ): RegistrationChapterSelection {
        val currentChapter = checkNotNull(page.currentChapter)
        if (page.isLatestChapterKnown) {
            val pageChapterWindow = page.chapters.distinctBy(ParsedChapter::sourceKey)
            val latestFirstWindow = if (
                pageChapterWindow.any { it.sourceKey == currentChapter.sourceKey }
            ) {
                pageChapterWindow
            } else {
                (listOf(currentChapter) + pageChapterWindow)
                    .distinctBy(ParsedChapter::sourceKey)
            }
            val inputIdentity = chapterUrlIdentity(inputUrl)
            val matchingChapters = inputIdentity?.let { identity ->
                latestFirstWindow.filter { chapterUrlIdentity(it.url) == identity }
            }.orEmpty()
            val entryChapter = matchingChapters.singleOrNull()
            if (entryChapter == null) {
                return RegistrationChapterSelection(
                    entryChapter = currentChapter,
                    chapters = listOf(currentChapter),
                    usedLatestFallback = true,
                )
            }
            val entryIndex = latestFirstWindow.indexOfFirst { it.sourceKey == entryChapter.sourceKey }
            return RegistrationChapterSelection(
                entryChapter = entryChapter,
                chapters = latestFirstWindow.take(entryIndex + 1),
                usedLatestFallback = false,
            )
        }

        val chapters = if (page.isChapterListComplete) {
            (page.chapters + currentChapter).distinctBy(ParsedChapter::sourceKey)
        } else {
            listOf(currentChapter)
        }
        return RegistrationChapterSelection(
            entryChapter = currentChapter,
            chapters = chapters,
            usedLatestFallback = false,
        )
    }

    private fun withRegistrationFallbackNotice(
        successMessage: String,
        chapterSelection: RegistrationChapterSelection,
    ): String =
        if (chapterSelection.usedLatestFallback) {
            "$successMessage\n${latestWindowFallbackMessage()}"
        } else {
            successMessage
        }

    private fun latestWindowFallbackMessage(): String = localizedMessage(
        english = "The chapter from this link was not found in the site's recent window. Registration will use the latest chapter found as its baseline.",
        portugueseBrazilian = "O capítulo deste link não foi encontrado na janela recente do site. O cadastro usará o capítulo mais recente encontrado como referência.",
    )

    private fun chapterUrlIdentity(rawUrl: String): ChapterUrlIdentity? {
        val uri = try {
            URI(rawUrl.trim()).normalize()
        } catch (_: URISyntaxException) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = DomainNormalizer.normalizedHostFromUrl(rawUrl) ?: return null
        val port = when {
            scheme == "http" && uri.port == 80 -> -1
            scheme == "https" && uri.port == 443 -> -1
            else -> uri.port
        }
        val path = uri.rawPath.orEmpty()
            .ifEmpty { "/" }
            .trimEnd('/')
            .ifEmpty { "/" }
        return ChapterUrlIdentity(
            scheme = scheme,
            host = host,
            port = port,
            path = path,
            query = uri.rawQuery,
        )
    }

    private companion object {
        const val CONFIGURATION_FORMAT_VERSION = 1
    }

    private data class RegistrationChapterSelection(
        val entryChapter: ParsedChapter,
        val chapters: List<ParsedChapter>,
        val usedLatestFallback: Boolean,
    )

    private data class ChapterUrlIdentity(
        val scheme: String,
        val host: String,
        val port: Int,
        val path: String,
        val query: String?,
    )
}
