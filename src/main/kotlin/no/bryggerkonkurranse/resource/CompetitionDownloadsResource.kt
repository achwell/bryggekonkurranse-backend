package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.service.CompetitionJudgeSheetDownloadService
import no.bryggerkonkurranse.service.JudgeSheetDownloadService
import no.bryggerkonkurranse.util.pdfAttachment
import no.bryggerkonkurranse.util.pdfLocale
import no.bryggerkonkurranse.util.userId
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.Locale
import java.util.UUID

@RestController
@Tag(name = "Competition downloads")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}/results", version = AUTH_VERSION)
class CompetitionDownloadsResource(
    private val judgeSheets: JudgeSheetDownloadService,
    private val competitionJudgeSheets: CompetitionJudgeSheetDownloadService,
) {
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
            competitionJudgeSheets.downloadCompetitionJudgeSheets(
                competitionId = competitionId,
                actorId = authentication.userId,
                locale = pdfLocale(lang = lang, locale = locale),
            ),
            "dommerskjema-konkurranse-$competitionId.pdf",
        )

}
