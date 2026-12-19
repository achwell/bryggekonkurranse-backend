package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.CompetitionResultsPreview
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.service.CompetitionReportService
import no.bryggerkonkurranse.service.CompetitionResultPublicationService
import no.bryggerkonkurranse.service.CompetitionResultsPreviewService
import no.bryggerkonkurranse.service.JudgeSheetDownloadService
import no.bryggerkonkurranse.service.PublishedCompetitionResultsService
import org.springframework.http.CacheControl
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.Locale
import java.util.UUID

@RestController
@Tag(name = "Competition results")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}/results", version = AUTH_VERSION)
class CompetitionResultsResource(
    private val previews: CompetitionResultsPreviewService,
    private val publicationService: CompetitionResultPublicationService,
    private val reports: CompetitionReportService,
    private val judgeSheets: JudgeSheetDownloadService,
    private val publishedResults: PublishedCompetitionResultsService,
) {
    @GetMapping
    @Operation(summary = "Get published competition results")
    fun getCompetitionResults(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "true") includeResults: Boolean,
    ): ResponseEntity<PublishedCompetitionResults> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(publishedResults.getPublished(competitionId = competitionId, actorId = authentication.userId, includeResults = includeResults))

    @GetMapping("/page")
    @Operation(summary = "Get a database page of published competition results")
    fun getCompetitionResultsPage(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "") search: String,
        @RequestParam(defaultValue = "rank") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
    ): ResponseEntity<PagedList<RankedBeerResult>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            publishedResults.getPublishedPage(competitionId, authentication.userId, page, size, search, sort, direction),
        )

    @GetMapping("/rounds/{roundId}/page")
    @Operation(summary = "Get a database page of published results for one judging round")
    fun getPublishedRoundResultsPage(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "") search: String,
        @RequestParam(defaultValue = "rank") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
    ): ResponseEntity<PagedList<RankedBeerResult>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            publishedResults.getPublishedRoundPage(competitionId, roundId, authentication.userId, page, size, search, sort, direction),
        )

    @GetMapping("/{entryId}/judge-sheets.pdf", produces = [MediaType.APPLICATION_PDF_VALUE])
    @Operation(summary = "Download judge sheets for an entry")
    @ApiResponse(
        responseCode = "200",
        description = "Published judge sheets",
        content = [Content(mediaType = MediaType.APPLICATION_PDF_VALUE, schema = Schema(type = "string", format = "binary"))],
    )
    fun downloadJudgeSheets(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
        @Parameter(description = "PDF language; defaults to Accept-Language", schema = Schema(allowableValues = ["nb", "en"]))
        @RequestParam(name = "lang", required = false) lang: String?,
        locale: Locale,
        @RequestParam(name = "roundId", required = false) roundId: String?,
    ): ResponseEntity<ByteArray> =
        pdfAttachment(
            judgeSheets.downloadJudgeSheets(
                competitionId = competitionId,
                entryId = entryId,
                actorId = authentication.userId,
                locale = pdfLocale(lang = lang, locale = locale),
                roundId = roundId,
            ),
            "dommerskjema-$entryId.pdf",
        )

    @GetMapping("/rounds/{roundId}/{entryId}/judge-sheets.pdf", produces = [MediaType.APPLICATION_PDF_VALUE])
    @Operation(summary = "Download judge sheets for an entry in a round")
    @ApiResponse(
        responseCode = "200",
        description = "Own judge sheets from a closed round",
        content = [Content(mediaType = MediaType.APPLICATION_PDF_VALUE, schema = Schema(type = "string", format = "binary"))],
    )
    fun downloadClosedRoundJudgeSheets(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
        @Parameter(description = "PDF language; defaults to Accept-Language", schema = Schema(allowableValues = ["nb", "en"]))
        @RequestParam(name = "lang", required = false) lang: String?,
        locale: Locale,
    ): ResponseEntity<ByteArray> =
        pdfAttachment(
            judgeSheets.downloadClosedRoundJudgeSheets(
                competitionId = competitionId,
                roundId = roundId,
                entryId = entryId,
                actorId = authentication.userId,
                locale = pdfLocale(lang = lang, locale = locale),
            ),
            "dommerskjema-$entryId.pdf",
        )

    @GetMapping("/judge-sheets.pdf", produces = [MediaType.APPLICATION_PDF_VALUE])
    @Operation(summary = "Download judge sheets for the competition")
    @ApiResponse(
        responseCode = "200",
        description = "Published judge sheets for the competition",
        content = [Content(mediaType = MediaType.APPLICATION_PDF_VALUE, schema = Schema(type = "string", format = "binary"))],
    )
    fun downloadCompetitionJudgeSheets(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Parameter(description = "PDF language; defaults to Accept-Language", schema = Schema(allowableValues = ["nb", "en"]))
        @RequestParam(name = "lang", required = false) lang: String?,
        locale: Locale,
    ): ResponseEntity<ByteArray> =
        pdfAttachment(
            judgeSheets.downloadCompetitionJudgeSheets(
                competitionId = competitionId,
                actorId = authentication.userId,
                locale = pdfLocale(lang = lang, locale = locale),
            ),
            "dommerskjema-konkurranse-$competitionId.pdf",
        )

    @GetMapping("/report.pdf", produces = [MediaType.APPLICATION_PDF_VALUE])
    fun downloadCompetitionReport(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        locale: Locale,
    ): ResponseEntity<ByteArray> =
        pdfAttachment(
            reports.downloadPdf(competitionId = competitionId, actorId = authentication.userId, locale = locale),
            "konkurranserapport-$competitionId.pdf",
        )

    @GetMapping("/report.csv", produces = ["text/csv"])
    fun downloadCompetitionReportCsv(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<ByteArray> =
        ResponseEntity
            .ok()
            .cacheControl(
                CacheControl.noStore(),
            ).header(
                HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=konkurranserapport-$competitionId.csv",
            ).contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
            .body(reports.downloadCsv(competitionId = competitionId, actorId = authentication.userId))

    private fun pdfLocale(
        lang: String?,
        locale: Locale,
    ): Locale =
        when (lang) {
            null -> {
                locale
            }

            "nb" -> {
                Locale.forLanguageTag("nb")
            }

            "en" -> {
                Locale.ENGLISH
            }

            else -> {
                throw org.springframework.web.server
                    .ResponseStatusException(HttpStatus.BAD_REQUEST)
            }
        }

    private fun pdfAttachment(
        pdf: ByteArray,
        filename: String,
    ): ResponseEntity<ByteArray> =
        ResponseEntity
            .ok()
            .contentType(MediaType.APPLICATION_PDF)
            .cacheControl(CacheControl.noStore())
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition
                    .attachment()
                    .filename(filename)
                    .build()
                    .toString(),
            ).body(pdf)

    @GetMapping("/preview")
    @Operation(summary = "Preview competition results before publication")
    fun previewCompetitionResults(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<CompetitionResultsPreview> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(previews.preview(competitionId = competitionId, actorId = authentication.userId))

    @PostMapping("/publish")
    @Operation(summary = "Publish competition results")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun publishCompetitionResults(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ) = publicationService.publish(competitionId = competitionId, actorId = authentication.userId)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
