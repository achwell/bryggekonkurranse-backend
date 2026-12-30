package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.service.JudgingRoundClosingService
import no.bryggerkonkurranse.service.JudgingRoundDeletionService
import no.bryggerkonkurranse.service.JudgingRoundService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import java.util.UUID

class JudgingRoundResourceTest {
    @Test
    fun `passes the authenticated actor and round request to the round service`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val request = JudgingRoundWrite(UUID.randomUUID(), JudgingStage.PRELIMINARY, "Round 1", listOf(UUID.randomUUID()))
        val expected = JudgingRound(UUID.randomUUID(), request.siteId, request.stage, request.name, false, request.entryIds)
        val rounds =
            mockk<JudgingRoundService> {
                every { createRound(competitionId, actorId, request) } returns expected
            }
        val resource = JudgingRoundResource(rounds, mockk<JudgingRoundClosingService>(), mockk<JudgingRoundDeletionService>())
        val authentication =
            UsernamePasswordAuthenticationToken(
                SessionUser(actorId, "judge@example.test", "password", "stamp", emptyList()),
                null,
                emptyList(),
            )

        val result = resource.createJudgingRound(competitionId, authentication, request)

        assertEquals(expected, result)
        verify(exactly = 1) { rounds.createRound(competitionId, actorId, request) }
    }

    @Test
    fun `passes authenticated actor to round deletion service`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val deletion = mockk<JudgingRoundDeletionService>(relaxed = true)
        val resource = JudgingRoundResource(mockk(), mockk(), deletion)
        val authentication =
            UsernamePasswordAuthenticationToken(
                SessionUser(actorId, "judge@example.test", "password", "stamp", emptyList()),
                null,
                emptyList(),
            )

        resource.deleteJudgingRound(competitionId, roundId, authentication)

        verify(exactly = 1) { deletion.deleteRound(competitionId, actorId, roundId) }
    }
}
