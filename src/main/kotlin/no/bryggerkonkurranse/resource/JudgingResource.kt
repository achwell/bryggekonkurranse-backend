package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.AssignJudge
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.JudgeReviewWrite
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingPanelAssignment
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.model.JudgingWorkspace
import no.bryggerkonkurranse.model.OrganizerAssignment
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.JudgeAssignmentQueryService
import no.bryggerkonkurranse.service.JudgeDisqualificationService
import no.bryggerkonkurranse.service.JudgeReviewService
import no.bryggerkonkurranse.service.JudgingPanelService
import no.bryggerkonkurranse.service.JudgingRoundService
import no.bryggerkonkurranse.service.JudgingWorkspaceService
import no.bryggerkonkurranse.service.ListPageQuery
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
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Judging")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}", version = AUTH_VERSION)
class JudgingResource(
    private val judgeReviews: JudgeReviewService,
    private val assignmentQueries: JudgeAssignmentQueryService,
    private val workspace: JudgingWorkspaceService,
    private val organizerAssignments: OrganizerJudgingAssignmentService,
    private val judgeDisqualification: JudgeDisqualificationService,
    private val panels: JudgingPanelService,
    private val rounds: JudgingRoundService,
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

    @PutMapping("/judging/sites/{siteId}")
    @Operation(summary = "Update a judging site")
    fun updateJudgingSite(
        @PathVariable competitionId: UUID,
        @PathVariable siteId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingSiteWrite,
    ): JudgingSite = panels.updateSite(competitionId = competitionId, actorId = authentication.userId, siteId = siteId, body = body)

    @PostMapping("/judging/rounds")
    @Operation(summary = "Create a judging round")
    @ResponseStatus(HttpStatus.CREATED)
    fun createJudgingRound(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingRoundWrite,
    ): JudgingRound = rounds.createRound(competitionId = competitionId, actorId = authentication.userId, body = body)

    @PostMapping("/judging/panels")
    @Operation(summary = "Create a judging panel")
    @ResponseStatus(HttpStatus.CREATED)
    fun createJudgingPanel(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelWrite,
    ): JudgingPanel = panels.createPanel(competitionId = competitionId, actorId = authentication.userId, body = body)

    @PutMapping("/judging/panels/{panelId}")
    @Operation(summary = "Update a judging panel")
    fun updateJudgingPanelDetails(
        @PathVariable competitionId: UUID,
        @PathVariable panelId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelWrite,
    ): JudgingPanel = panels.updatePanel(competitionId = competitionId, actorId = authentication.userId, panelId = panelId, body = body)

    @DeleteMapping("/judging/panels/{panelId}")
    @Operation(summary = "Delete a judging panel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteJudgingPanel(
        @PathVariable competitionId: UUID,
        @PathVariable panelId: UUID,
        authentication: Authentication,
    ) = panels.deletePanel(competitionId = competitionId, actorId = authentication.userId, panelId = panelId)

    @PutMapping("/judging/rounds/{roundId}/panel")
    @Operation(summary = "Assign a panel to a judging round")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun updateJudgingPanel(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelAssignment,
    ) = panels.assignPanel(competitionId = competitionId, actorId = authentication.userId, roundId = roundId, panelId = body.panelId)

    @DeleteMapping("/judging/rounds/{roundId}")
    @Operation(summary = "Delete a judging round")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteJudgingRound(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
    ) = rounds.deleteRound(competitionId = competitionId, actorId = authentication.userId, roundId = roundId)

    @PostMapping("/judging/rounds/{roundId}/close")
    @Operation(summary = "Close a judging round")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun closeJudgingRound(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
    ) = rounds.closeRound(competitionId = competitionId, actorId = authentication.userId, roundId = roundId)

    @GetMapping("/judge-assignments")
    @Operation(summary = "List the current judge's assignments")
    fun listJudgeAssignments(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<List<JudgeAssignment>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(assignmentQueries.assignedBeers(competitionId = competitionId, judgeId = authentication.userId))

    @GetMapping("/judge-assignments/page")
    @Operation(summary = "List a page of the current judge's assignments")
    fun listJudgeAssignmentsPage(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "name") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
        @RequestParam(defaultValue = "") search: String,
    ): ResponseEntity<PagedList<JudgeAssignment>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            assignmentQueries.assignedBeersPage(
                competitionId = competitionId,
                judgeId = authentication.userId,
                query = ListPageQuery(page, size, sort, direction, search),
            ),
        )

    @PutMapping("/judge-assignments/{assignmentId}")
    @Operation(summary = "Save a judge review")
    fun saveJudgeReview(
        @PathVariable competitionId: UUID,
        @PathVariable assignmentId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgeReviewWrite,
    ): JudgeAssignment =
        judgeReviews.review(competitionId = competitionId, judgeId = authentication.userId, assignmentId = assignmentId, body = body)

    @PutMapping("/judge-assignments/{assignmentId}/disqualification")
    @Operation(summary = "Disqualify an assigned entry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun disqualifyAssignedEntry(
        @PathVariable competitionId: UUID,
        @PathVariable assignmentId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: DisqualificationWrite,
    ) = judgeDisqualification.disqualify(competitionId = competitionId, judgeId = authentication.userId, assignmentId = assignmentId, body = body)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
