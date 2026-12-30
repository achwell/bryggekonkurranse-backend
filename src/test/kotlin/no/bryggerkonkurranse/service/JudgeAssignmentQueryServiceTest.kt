package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.mapper.JudgeAssignmentMapper
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentEligibilityRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import java.util.UUID

class JudgeAssignmentQueryServiceTest {
    @Test
    fun `returns an empty assignment page without loading assignment details`() {
        val competitionId = UUID.randomUUID()
        val judgeId = UUID.randomUUID()
        val judge =
            mockk<User> {
                every { roles } returns mutableSetOf(Role.MASTER)
                every { isMaster() } returns true
            }
        val eligibility =
            mockk<JudgingAssignmentEligibilityRepository> {
                every { findEligibleAssignmentIds(competitionId, judgeId, "", false, any()) } returns PageImpl(emptyList())
            }
        val assignments = mockk<JudgingAssignmentRepository>(relaxed = true)
        val service =
            JudgeAssignmentQueryService(
                assignmentAccess = mockk { every { requireJudge(competitionId, judgeId) } returns judge },
                assignments = assignments,
                assignmentEligibility = eligibility,
                entries = mockk<BeerEntryRepository>(relaxed = true),
                roundInfoRepository = mockk<JudgingRoundInfoRepository>(relaxed = true),
                roundDetailRepository = mockk<JudgingRoundDetailsRepository>(relaxed = true),
                judgeNumbers = mockk<CompetitionJudgeNumberRepository>(relaxed = true),
                mapper = mockk<JudgeAssignmentMapper>(relaxed = true),
            )

        (val items, val totalItems) = service.assignedBeersPage(competitionId, judgeId, ListPageQuery(0, 25, "name", "asc", ""))

        assertEquals(emptyList<no.bryggerkonkurranse.model.JudgeAssignment>(), items)
        assertEquals(0, totalItems)
        verify(exactly = 0) { assignments.findAllWithDetailsByIdIn(any()) }
        verify { eligibility.findEligibleAssignmentIds(competitionId, judgeId, "", false, any()) }
    }
}
