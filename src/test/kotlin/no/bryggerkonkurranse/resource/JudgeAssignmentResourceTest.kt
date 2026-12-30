package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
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
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import java.util.UUID

class JudgeAssignmentResourceTest {
    @Test
    fun `assignment list delegates with authenticated judge and disables caching`() {
        val competitionId = UUID.randomUUID()
        val judgeId = UUID.randomUUID()
        val assignments = listOf(mockk<JudgeAssignment>())
        val queries =
            mockk<JudgeAssignmentQueryService> {
                every { assignedBeers(competitionId, judgeId) } returns assignments
            }
        val resource = resource(queries = queries)

        val response = resource.listJudgeAssignments(competitionId, authentication(judgeId))

        assertSame(assignments, response.body)
        assertTrue(response.headers.cacheControl!!.contains("no-store"))
        verify { queries.assignedBeers(competitionId, judgeId) }
    }

    @Test
    fun `paged assignments forward query fields and authenticated judge`() {
        val competitionId = UUID.randomUUID()
        val judgeId = UUID.randomUUID()
        val page = PagedList<JudgeAssignment>(emptyList(), page = 2, size = 10, totalItems = 0, totalPages = 0)
        val querySlot = slot<ListPageQuery>()
        val queries =
            mockk<JudgeAssignmentQueryService> {
                every { assignedBeersPage(competitionId, judgeId, capture(querySlot)) } returns page
            }
        val resource = resource(queries = queries)

        val response =
            resource.listJudgeAssignmentsPage(
                competitionId = competitionId,
                authentication = authentication(judgeId),
                page = 2,
                size = 10,
                sort = "score",
                direction = "desc",
                search = "IPA",
            )

        assertSame(page, response.body)
        assertEquals(ListPageQuery(2, 10, "score", "desc", "IPA"), querySlot.captured)
        assertTrue(response.headers.cacheControl!!.contains("no-store"))
    }

    @Test
    fun `review update delegates and returns the updated assignment`() {
        val competitionId = UUID.randomUUID()
        val assignmentId = UUID.randomUUID()
        val judgeId = UUID.randomUUID()
        val body = JudgeReviewWrite(score = 42.0)
        val updated = mockk<JudgeAssignment>()
        val reviews =
            mockk<JudgeReviewService> {
                every { review(competitionId, judgeId, assignmentId, body) } returns updated
            }
        val resource = resource(reviews = reviews)

        val response = resource.saveJudgeReview(competitionId, assignmentId, authentication(judgeId), body)

        assertSame(updated, response)
        verify { reviews.review(competitionId, judgeId, assignmentId, body) }
    }

    @Test
    fun `assigned entry disqualification delegates to judge disqualification service`() {
        val competitionId = UUID.randomUUID()
        val assignmentId = UUID.randomUUID()
        val judgeId = UUID.randomUUID()
        val body = DisqualificationWrite("reason")
        val disqualifications =
            mockk<JudgeDisqualificationService> {
                every { disqualify(competitionId, judgeId, assignmentId, body) } returns Unit
            }
        val resource = resource(disqualifications = disqualifications)

        resource.disqualifyAssignedEntry(competitionId, assignmentId, authentication(judgeId), body)

        verify { disqualifications.disqualify(competitionId, judgeId, assignmentId, body) }
    }

    @Test
    fun `resource keeps existing base and endpoint routes`() {
        val base =
            JudgeAssignmentResource::class.java
                .getAnnotation(RequestMapping::class.java)
                .value
                .single()
        val methods = JudgeAssignmentResource::class.java.declaredMethods.associateBy { it.name }

        assertEquals("$COMPETITIONS_API_PATH/{competitionId}", base)
        assertEquals(
            "/judge-assignments",
            methods
                .getValue("listJudgeAssignments")
                .getAnnotation(GetMapping::class.java)
                .value
                .single(),
        )
        assertEquals(
            "/judge-assignments/page",
            methods
                .getValue("listJudgeAssignmentsPage")
                .getAnnotation(GetMapping::class.java)
                .value
                .single(),
        )
        assertEquals(
            "/judge-assignments/{assignmentId}",
            methods
                .getValue("saveJudgeReview")
                .getAnnotation(PutMapping::class.java)
                .value
                .single(),
        )
        assertEquals(
            "/judge-assignments/{assignmentId}/disqualification",
            methods
                .getValue("disqualifyAssignedEntry")
                .getAnnotation(PutMapping::class.java)
                .value
                .single(),
        )
    }

    private fun resource(
        queries: JudgeAssignmentQueryService = mockk(),
        reviews: JudgeReviewService = mockk(),
        disqualifications: JudgeDisqualificationService = mockk(),
    ) = JudgeAssignmentResource(reviews, queries, disqualifications)

    private fun authentication(judgeId: UUID): Authentication {
        val sessionUser =
            mockk<SessionUser> {
                every { this@mockk.userId } returns judgeId
            }
        return mockk {
            every { this@mockk.principal } returns sessionUser
        }
    }
}
