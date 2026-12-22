package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.service.ClosedRoundJudgeSheetDownloadService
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
class ClosedRoundJudgeSheetDownloadResource(
    private val closedRoundJudgeSheets: ClosedRoundJudgeSheetDownloadService,
) {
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
            closedRoundJudgeSheets.download(
                competitionId = competitionId,
                roundId = roundId,
                entryId = entryId,
                actorId = authentication.userId,
                locale = pdfLocale(lang = lang, locale = locale),
            ),
            "dommerskjema-$entryId.pdf",
        )
}
