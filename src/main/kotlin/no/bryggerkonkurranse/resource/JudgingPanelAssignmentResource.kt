package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.model.JudgingPanelAssignment
import no.bryggerkonkurranse.service.JudgingPanelAssignmentService
import no.bryggerkonkurranse.util.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Judging")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}", version = AUTH_VERSION)
class JudgingPanelAssignmentResource(
    private val assignments: JudgingPanelAssignmentService,
) {
    @PutMapping("/judging/rounds/{roundId}/panel")
    @Operation(operationId = "updateJudgingPanel", summary = "Assign a panel to a judging round")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun assignPanel(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelAssignment,
    ) = assignments.assignPanel(competitionId, authentication.userId, roundId, body.panelId)
}
