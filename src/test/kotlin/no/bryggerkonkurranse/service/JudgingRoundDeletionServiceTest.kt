package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgingRoundDeletionServiceTest {
    @Test
    fun `deletes an unscored panel managed round and synchronizes sites`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val commands = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val siteCommands = mockk<JudgingSiteCommandRepository>(relaxed = true)
        val service =
            service(
                policy = JudgingRoundInfoRepository.RoundPolicy(closed = false, panelManaged = true, hasScoredAssignments = false),
                commands = commands,
                siteCommands = siteCommands,
            )

        service.deleteRound(competitionId, actorId, roundId)

        verify(exactly = 1) { commands.deleteRound(roundId) }
        verify(exactly = 1) { siteCommands.syncSites(competitionId) }
    }

    @Test
    fun `rejects deleting a round with a scored assignment`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val commands = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val service =
            service(
                policy = JudgingRoundInfoRepository.RoundPolicy(closed = false, panelManaged = false, hasScoredAssignments = true),
                commands = commands,
            )

        val failure = assertThrows(ResponseStatusException::class.java) { service.deleteRound(competitionId, actorId, roundId) }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { commands.deleteRound(any()) }
    }

    private fun service(
        policy: JudgingRoundInfoRepository.RoundPolicy,
        commands: JudgingRoundCommandRepository,
        siteCommands: JudgingSiteCommandRepository = mockk(relaxed = true),
    ) = JudgingRoundDeletionService(
        competitionAccess = mockk { every { manageableCompetition(any(), any()) } returns mockk<Competition>() },
        statusPolicy = mockk(relaxed = true),
        roundCommands = commands,
        roundInfo = mockk { every { roundPolicy(any(), any()) } returns policy },
        siteCommands = siteCommands,
    )
}
