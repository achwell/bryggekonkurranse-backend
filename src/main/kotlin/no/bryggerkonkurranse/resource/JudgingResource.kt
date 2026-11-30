package no.bryggerkonkurranse.resource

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
import no.bryggerkonkurranse.service.JudgingPlanService
import no.bryggerkonkurranse.service.JudgingService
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
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}", version = AUTH_VERSION)
class JudgingResource(private val judging: JudgingService, private val plan: JudgingPlanService) {
    @PutMapping("/judging/entries/{entryId}/disqualification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun disqualifyEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: DisqualificationWrite,
    ) = plan.disqualify(competitionId, authentication.userId, entryId, body)

    @DeleteMapping("/judging/entries/{entryId}/disqualification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reinstateEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
    ) = plan.reinstate(competitionId, authentication.userId, entryId)

    @GetMapping("/judging")
    fun getJudgingWorkspace(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<JudgingWorkspace> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(judging.workspace(competitionId, authentication.userId))

    @PostMapping("/judging")
    @ResponseStatus(HttpStatus.CREATED)
    fun assignJudge(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: AssignJudge,
    ): OrganizerAssignment = judging.assign(competitionId, authentication.userId, body)

    @DeleteMapping("/judging/{assignmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun removeJudgeAssignment(
        @PathVariable competitionId: UUID,
        @PathVariable assignmentId: UUID,
        authentication: Authentication,
    ) = judging.remove(competitionId, authentication.userId, assignmentId)

    @PutMapping("/judging/sites/{siteId}")
    fun updateJudgingSite(
        @PathVariable competitionId: UUID,
        @PathVariable siteId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingSiteWrite,
    ): JudgingSite = plan.updateSite(competitionId, authentication.userId, siteId, body)

    @PostMapping("/judging/rounds")
    @ResponseStatus(HttpStatus.CREATED)
    fun createJudgingRound(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingRoundWrite,
    ): JudgingRound = plan.createRound(competitionId, authentication.userId, body)

    @PostMapping("/judging/panels")
    @ResponseStatus(HttpStatus.CREATED)
    fun createJudgingPanel(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelWrite,
    ): JudgingPanel = plan.createPanel(competitionId, authentication.userId, body)

    @PutMapping("/judging/rounds/{roundId}/panel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun updateJudgingPanel(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelAssignment,
    ) = plan.assignPanel(competitionId, authentication.userId, roundId, body.panelId)

    @DeleteMapping("/judging/rounds/{roundId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteJudgingRound(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
    ) = plan.deleteRound(competitionId, authentication.userId, roundId)

    @PostMapping("/judging/rounds/{roundId}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun closeJudgingRound(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
    ) = plan.closeRound(competitionId, authentication.userId, roundId)

    @GetMapping("/judge-assignments")
    fun listJudgeAssignments(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<List<JudgeAssignment>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(judging.assignedBeers(competitionId, authentication.userId))

    @PutMapping("/judge-assignments/{assignmentId}")
    fun saveJudgeReview(
        @PathVariable competitionId: UUID,
        @PathVariable assignmentId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgeReviewWrite,
    ): JudgeAssignment = judging.review(competitionId, authentication.userId, assignmentId, body)

    @PutMapping("/judge-assignments/{assignmentId}/disqualification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun disqualifyAssignedEntry(
        @PathVariable competitionId: UUID,
        @PathVariable assignmentId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: DisqualificationWrite,
    ) = judging.disqualify(competitionId, authentication.userId, assignmentId, body)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
