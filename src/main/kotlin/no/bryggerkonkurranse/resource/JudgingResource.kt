package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.AssignJudge
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.model.JudgingWorkspace
import no.bryggerkonkurranse.model.OrganizerAssignment
import no.bryggerkonkurranse.service.JudgingWorkspaceService
import no.bryggerkonkurranse.service.OrganizerJudgingAssignmentService
import no.bryggerkonkurranse.service.OrganizerEntryDisqualificationService
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Judging")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}", version = AUTH_VERSION)
class JudgingResource(
    private val workspace: JudgingWorkspaceService,
    private val organizerAssignments: OrganizerJudgingAssignmentService,
    private val entryDisqualification: OrganizerEntryDisqualificationService,
) {
    @PutMapping("/judging/entries/{entryId}/disqualification")
    @Operation(summary = "Disqualify a competition entry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun disqualifyEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: DisqualificationWrite,
    ) = entryDisqualification.disqualify(competitionId = competitionId, actorId = authentication.userId, entryId = entryId, body = body)

    @DeleteMapping("/judging/entries/{entryId}/disqualification")
    @Operation(summary = "Reinstate a disqualified competition entry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reinstateEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
    ) = entryDisqualification.reinstate(competitionId = competitionId, actorId = authentication.userId, entryId = entryId)

    @GetMapping("/judging")
    @Operation(summary = "Get the judging workspace")
    fun getJudgingWorkspace(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<JudgingWorkspace> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(workspace.workspace(competitionId = competitionId, actorId = authentication.userId))

    @PostMapping("/judging")
    @Operation(summary = "Assign a judge to an entry")
    @ResponseStatus(HttpStatus.CREATED)
    fun assignJudge(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: AssignJudge,
    ): OrganizerAssignment = organizerAssignments.assign(competitionId = competitionId, actorId = authentication.userId, body = body)

    @DeleteMapping("/judging/{assignmentId}")
    @Operation(summary = "Remove a judge assignment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun removeJudgeAssignment(
        @PathVariable competitionId: UUID,
        @PathVariable assignmentId: UUID,
        authentication: Authentication,
    ) = organizerAssignments.remove(competitionId = competitionId, actorId = authentication.userId, assignmentId = assignmentId)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
