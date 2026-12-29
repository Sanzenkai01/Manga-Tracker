package com.sanzenkai.mangatracker.core.parser.engine

import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.parser.api.ParsedSitePage
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.ParserMatch
import com.sanzenkai.mangatracker.core.parser.api.SiteParseIssue
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.core.parser.api.SiteParser
import org.json.JSONException
import org.json.JSONObject
import java.math.BigDecimal
import java.net.URI
import java.net.URISyntaxException

interface SiteParserModel {
    val id: String
    val displayName: String

    fun match(domain: String, document: ParserDocument): ParserMatch?

    fun parse(domain: String, document: ParserDocument): SiteParseResult
}

interface GenericSiteParser

class ParserBackedSiteParserModel(
    override val id: String,
    override val displayName: String,
    private val parserForDomain: (String) -> SiteParser,
    private val systemSignature: (String, ParserDocument) -> Boolean = { _, _ -> true },
) : SiteParserModel {
    override fun match(domain: String, document: ParserDocument): ParserMatch? {
        if (DomainNormalizer.normalizedHostFromUrl(document.pageUrl) != domain ||
            DomainNormalizer.normalizedHostFromUrl(document.requestedUrl) != domain ||
            !systemSignature(domain, document)
        ) {
            return null
        }
        return parserForDomain(domain).match(document)
    }

    override fun parse(domain: String, document: ParserDocument): SiteParseResult {
        if (DomainNormalizer.normalizedHostFromUrl(document.pageUrl) != domain ||
            DomainNormalizer.normalizedHostFromUrl(document.requestedUrl) != domain
        ) {
            return SiteParseResult.RequiresConfiguration(
                reason = localizedMessage(
                    "The page and requested link must belong to the selected domain.",
                    "A página e o link solicitado precisam pertencer ao domínio selecionado.",
                ),
                issue = SiteParseIssue.NO_MATCH,
            )
        }
        return parserForDomain(domain).parse(document)
    }
}

data class SiteParserModelCandidate(
    val modelId: String,
    val displayName: String,
    val confidence: Int,
    val evidence: String,
    val page: ParsedSitePage,
)

data class SiteParserModelConfiguration(
    val normalizedHost: String,
    val modelId: String,
)

sealed interface SiteParserModelConfigurationDecodeResult {
    data class Success(val configuration: SiteParserModelConfiguration) :
        SiteParserModelConfigurationDecodeResult

    data class Failure(val reason: String) : SiteParserModelConfigurationDecodeResult
}

object SiteParserModelConfigurationCodec {
    const val PARSER_ID_PREFIX = "model:"
    const val FORMAT_VERSION = 1

    fun parserId(modelId: String): String = "$PARSER_ID_PREFIX$modelId"

    fun modelId(parserId: String): String? =
        parserId.takeIf { it.startsWith(PARSER_ID_PREFIX) }
            ?.removePrefix(PARSER_ID_PREFIX)
            ?.takeIf(String::isNotBlank)

    fun encode(configuration: SiteParserModelConfiguration): String =
        JSONObject()
            .put("normalizedHost", configuration.normalizedHost)
            .put("modelId", configuration.modelId)
            .toString()

    fun decode(encoded: String): SiteParserModelConfigurationDecodeResult {
        val root = try {
            JSONObject(encoded)
        } catch (_: JSONException) {
            return SiteParserModelConfigurationDecodeResult.Failure(
                localizedMessage(
                    "The saved parser model configuration is not valid JSON.",
                    "A configuração salva do modelo de parser não é um JSON válido.",
                ),
            )
        }
        val configuration = try {
            SiteParserModelConfiguration(
                normalizedHost = root.getString("normalizedHost"),
                modelId = root.getString("modelId"),
            )
        } catch (_: JSONException) {
            return SiteParserModelConfigurationDecodeResult.Failure(
                localizedMessage(
                    "The saved parser model configuration is incomplete.",
                    "A configuração salva do modelo de parser está incompleta.",
                ),
            )
        }
        if (DomainNormalizer.normalizeHost(configuration.normalizedHost) !=
            configuration.normalizedHost ||
            configuration.modelId.isBlank()
        ) {
            return SiteParserModelConfigurationDecodeResult.Failure(
                localizedMessage(
                    "The saved parser model configuration is invalid.",
                    "A configuração salva do modelo de parser é inválida.",
                ),
            )
        }
        return SiteParserModelConfigurationDecodeResult.Success(configuration)
    }
}

internal fun ParsedSitePage.isValidForModel(
    document: ParserDocument,
    domain: String,
): Boolean {
    val parsedSeriesUrl = seriesUrl ?: return false
    if (title.isNullOrBlank() ||
        parsedSeriesUrl.isBlank() ||
        DomainNormalizer.normalizedHostFromUrl(parsedSeriesUrl) != domain ||
        !isLatestChapterKnown ||
        chapters.size < MIN_MODEL_CHAPTERS
    ) {
        return false
    }

    var chapterSeriesKey: String? = null
    val numberedChapters = chapters.map { chapter ->
        if (DomainNormalizer.normalizedHostFromUrl(chapter.url) != domain) {
            return false
        }
        val seriesKey = PageMetadataExtractor.chapterSeriesKey(chapter.url) ?: return false
        if (chapterSeriesKey == null) {
            chapterSeriesKey = seriesKey
        } else if (chapterSeriesKey != seriesKey) {
            return false
        }
        val number = PageMetadataExtractor.findChapterIdentity(chapter.label)?.second
            ?.toBigDecimalOrNull()
            ?: PageMetadataExtractor.findChapterIdentity(chapter.url)?.second?.toBigDecimalOrNull()
            ?: return false
        chapter to number.stripTrailingZeros()
    }
    if (numberedChapters.map { it.second }.distinct().size != numberedChapters.size ||
        numberedChapters.zipWithNext().any { (newer, older) -> newer.second <= older.second }
    ) {
        return false
    }

    val current = currentChapter ?: return false
    if (chapters.none { it.url == current.url || it.sourceKey == current.sourceKey }) return false

    val requestedUrl = document.requestedUrl
    if (PageMetadataExtractor.findChapterIdentity(requestedUrl) != null) {
        val requestedUri = try {
            URI(requestedUrl).normalize()
        } catch (_: URISyntaxException) {
            return false
        }
        if (DomainNormalizer.normalizedHostFromUrl(requestedUrl) != domain ||
            chapters.none { chapter ->
                val chapterUri = try {
                    URI(chapter.url).normalize()
                } catch (_: URISyntaxException) {
                    return@none false
                }
                DomainNormalizer.normalizedHostFromUrl(chapter.url) == domain &&
                    chapterUri.path.orEmpty().trimEnd('/') ==
                    requestedUri.path.orEmpty().trimEnd('/')
            }
        ) {
            return false
        }
    }
    return true
}

private const val MIN_MODEL_CHAPTERS = 3
