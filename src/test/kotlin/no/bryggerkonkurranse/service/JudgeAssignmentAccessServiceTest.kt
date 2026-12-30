package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgeAssignmentAccessServiceTest {
    @Test
    fun `loads and authorizes the judge before returning the assignment context`() {
        val competitionId = UUID.randomUUID()
        val judgeId = UUID.randomUUID()
        val judge = mockk<User>()
        val competition = mockk<Competition>()
        val users =
            mockk<UserRepository> {
                every { findForJudgingAssignmentsById(judgeId) } returns judge
            }
        val competitions =
            mockk<CompetitionRepository> {
                every { findWithOrganization(competitionId) } returns competition
            }
        val policy = mockk<JudgeCompetitionAccessPolicy>(relaxed = true)
        val service = JudgeAssignmentAccessService(users, competitions, policy)

        val result = service.requireJudge(competitionId, judgeId)

        assertSame(judge, result)
        verify { policy.requireJudge(judge, competition) }
    }

    @Test
    fun `returns unauthorized when the judge does not exist`() {
        val judgeId = UUID.randomUUID()
        val competitions = mockk<CompetitionRepository>()
        val service =
            JudgeAssignmentAccessService(
                users = mockk { every { findForJudgingAssignmentsById(judgeId) } returns null },
                competitions = competitions,
                accessPolicy = mockk(),
            )

        val exception =
            assertThrows(ResponseStatusException::class.java) {
                service.requireJudge(UUID.randomUUID(), judgeId)
            }

        assertEquals(HttpStatus.UNAUTHORIZED, HttpStatus.valueOf(exception.statusCode.value()))
        verify(exactly = 0) { competitions.findWithOrganization(any()) }
    }
}
