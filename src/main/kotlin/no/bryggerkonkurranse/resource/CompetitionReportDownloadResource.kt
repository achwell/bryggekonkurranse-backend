package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.service.CompetitionReportService
import no.bryggerkonkurranse.util.pdfAttachment
import no.bryggerkonkurranse.util.userId
import org.springframework.http.CacheControl
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.Locale
import java.util.UUID

@RestController
@Tag(name = "Competition downloads")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}/results", version = AUTH_VERSION)
class CompetitionReportDownloadResource(
    private val reports: CompetitionReportService,
) {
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
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=konkurranserapport-$competitionId.csv")
            .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
            .body(reports.downloadCsv(competitionId = competitionId, actorId = authentication.userId))
}
