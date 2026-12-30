package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class CompetitionStatusPolicyTest {
    @Test
    fun `does not allow returning to planning after entries exist`() {
        val competitionId = UUID.randomUUID()
        val competition = competition(competitionId, CompetitionStatus.REGISTRATION)
        val entries =
            mockk<BeerEntryRepository> {
                every { existsByCompetitionId(competitionId) } returns true
            }
        val policy = CompetitionStatusPolicy(entries, mockk())

        assertFalse(policy.canTransition(competition, CompetitionStatus.PLANNING))
    }

    @Test
    fun `allows the current status without querying repositories`() {
        val competition = competition(UUID.randomUUID(), CompetitionStatus.REGISTRATION)
        val entries = mockk<BeerEntryRepository>()
        val progress = mockk<JudgingProgressRepository>()
        val policy = CompetitionStatusPolicy(entries, progress)

        assertTrue(policy.canTransition(competition, CompetitionStatus.REGISTRATION))

        verify(exactly = 0) { entries.existsByCompetitionId(any()) }
        verify(exactly = 0) { progress.hasJudgingBeenDone(any()) }
    }

    @Test
    fun `does not start judging before flights are ready`() {
        val competitionId = UUID.randomUUID()
        val competition = competition(competitionId, CompetitionStatus.REGISTRATION)
        val progress =
            mockk<JudgingProgressRepository> {
                every { readyForJudging(competitionId) } returns false
            }
        val policy = CompetitionStatusPolicy(mockk(), progress)

        assertFalse(policy.canTransition(competition, CompetitionStatus.JUDGING))
    }

    @Test
    fun `starts judging when flights exist and every entry is placed`() {
        val competitionId = UUID.randomUUID()
        val competition = competition(competitionId, CompetitionStatus.REGISTRATION)
        val progress =
            mockk<JudgingProgressRepository> {
                every { readyForJudging(competitionId) } returns true
            }
        val policy = CompetitionStatusPolicy(mockk(), progress)

        assertTrue(policy.canTransition(competition, CompetitionStatus.JUDGING))
    }

    private fun competition(
        id: UUID,
        status: CompetitionStatus,
    ) = mockk<Competition> {
        every { this@mockk.id } returns id
        every { this@mockk.status } returns status
        every { registrationDeadline } returns null
    }
}
