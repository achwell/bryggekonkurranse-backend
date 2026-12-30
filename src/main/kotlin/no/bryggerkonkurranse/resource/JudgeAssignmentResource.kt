package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.JudgeReviewWrite
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.JudgeAssignmentQueryService
import no.bryggerkonkurranse.service.JudgeDisqualificationService
import no.bryggerkonkurranse.service.JudgeReviewService
import no.bryggerkonkurranse.service.ListPageQuery
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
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
class JudgeAssignmentResource(
    private val judgeReviews: JudgeReviewService,
    private val assignmentQueries: JudgeAssignmentQueryService,
    private val judgeDisqualification: JudgeDisqualificationService,
) {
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
    ) = judgeDisqualification
        .disqualify(competitionId = competitionId, judgeId = authentication.userId, assignmentId = assignmentId, body = body)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
