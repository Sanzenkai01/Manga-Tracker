package com.sanzenkai.mangatracker.core.parser.engine

import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseIssue
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult

class SiteDiscoveryEngine(
    private val registry: ParserRegistry,
    private val models: Set<SiteParserModel> = emptySet(),
) {
    fun discover(
        document: ParserDocument,
        manualConfiguration: ManualSiteConfiguration? = null,
        selectedModelId: String? = null,
    ): SiteParseResult {
        if (manualConfiguration != null) {
            val manualParser = ManualCssRegexParser(manualConfiguration)
            if (manualParser.match(document) != null) return manualParser.parse(document)
        }
        if (selectedModelId != null) return parseModel(document, selectedModelId)

        var bestConfigurationRequest: SiteParseResult.RequiresConfiguration? = null
        var firstFailure: SiteParseResult.Failure? = null
        for (candidate in registry.candidates(document)) {
            when (val result = candidate.parser.parse(document)) {
                is SiteParseResult.Success -> return result
                is SiteParseResult.RequiresConfiguration -> {
                    if (bestConfigurationRequest == null) bestConfigurationRequest = result
                }
                is SiteParseResult.Failure -> {
                    if (firstFailure == null) firstFailure = result
                }
            }
        }
        return bestConfigurationRequest
            ?: firstFailure
            ?: SiteParseResult.RequiresConfiguration(
                reason = localizedMessage(
                    "No parser recognized this page. Configure selectors for this domain.",
                    "Nenhum parser reconheceu esta página. Configure seletores para este domínio.",
                ),
                issue = SiteParseIssue.NO_MATCH,
            )
    }

    fun hasSiteSpecificParserMatch(document: ParserDocument): Boolean =
        registry.candidates(document).any { it.parser !is GenericSiteParser }

    fun modelCandidates(document: ParserDocument): List<SiteParserModelCandidate> {
        val domain = DomainNormalizer.normalizedHostFromUrl(document.pageUrl) ?: return emptyList()
        if (DomainNormalizer.normalizedHostFromUrl(document.requestedUrl) != domain) {
            return emptyList()
        }
        return models.mapNotNull { model ->
            val match = model.match(domain, document) ?: return@mapNotNull null
            val page = (model.parse(domain, document) as? SiteParseResult.Success)?.page
                ?: return@mapNotNull null
            if (!page.isValidForModel(document, domain)) return@mapNotNull null
            SiteParserModelCandidate(
                modelId = model.id,
                displayName = model.displayName,
                confidence = match.confidence,
                evidence = match.evidence,
                page = page,
            )
        }.sortedWith(
            compareByDescending<SiteParserModelCandidate> { it.confidence }
                .thenBy(SiteParserModelCandidate::modelId),
        )
    }

    fun modelDisplayName(modelId: String): String? =
        models.firstOrNull { it.id == modelId }?.displayName

    private fun parseModel(document: ParserDocument, modelId: String): SiteParseResult {
        val domain = DomainNormalizer.normalizedHostFromUrl(document.pageUrl)
            ?: return modelConfigurationRequired()
        val model = models.firstOrNull { it.id == modelId }
            ?: return modelConfigurationRequired()
        if (model.match(domain, document) == null) {
            return SiteParseResult.RequiresConfiguration(
                reason = localizedMessage(
                    "The selected parser model no longer recognizes this page. Saved manga data was kept unchanged.",
                    "O modelo de parser selecionado não reconhece mais esta página. Os dados salvos do mangá foram mantidos.",
                ),
                issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
            )
        }
        val result = model.parse(domain, document)
        if (result !is SiteParseResult.Success || result.page.isValidForModel(document, domain)) {
            return result
        }
        return SiteParseResult.RequiresConfiguration(
            reason = localizedMessage(
                "The selected parser model did not validate a complete recent chapter window. Saved manga data was kept unchanged.",
                "O modelo de parser selecionado não validou uma sequência recente completa de capítulos. Os dados salvos do mangá foram mantidos.",
            ),
            preview = result.page,
            issue = SiteParseIssue.INCOMPLETE_CHAPTER_LIST,
        )
    }

    private fun modelConfigurationRequired() = SiteParseResult.RequiresConfiguration(
        reason = localizedMessage(
            "The saved parser model is unavailable or invalid.",
            "O modelo de parser salvo está indisponível ou é inválido.",
        ),
        issue = SiteParseIssue.NO_MATCH,
    )
}
