package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.CompetitionResultsPreview
import no.bryggerkonkurranse.service.CompetitionResultPublicationService
import no.bryggerkonkurranse.service.CompetitionResultsPreviewService
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Competition results")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}/results", version = AUTH_VERSION)
class CompetitionResultsPublicationResource(
    private val previews: CompetitionResultsPreviewService,
    private val publications: CompetitionResultPublicationService,
) {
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
    ) = publications.publish(competitionId = competitionId, actorId = authentication.userId)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
