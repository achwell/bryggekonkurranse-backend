package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgingRoundClosingServiceTest {
    @Test
    fun `refuses to close a round with an unfinished active assignment`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val entry =
            mockk<BeerEntry> {
                every { id } returns entryId
                every { disqualificationComment } returns null
            }
        val round = judgingRound(roundId, listOf(entryId))
        val assignment =
            mockk<JudgingAssignment> {
                every { this@mockk.entry } returns entry
                every { score } returns null
            }
        val details =
            mockk<JudgingRoundDetailsRepository> {
                every { round(competitionId, roundId, includePanelMembers = true) } returns round
            }
        val assignments =
            mockk<JudgingAssignmentRepository> {
                every { findAllByRoundId(roundId) } returns listOf(assignment)
            }
        val entries =
            mockk<BeerEntryRepository> {
                every { findAllByCompetitionIdOrderByNameAscIdAsc(competitionId) } returns listOf(entry)
            }
        val commands = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val service = service(details, entries, assignments, commands)

        val failure = assertThrows(ResponseStatusException::class.java) { service.closeRound(competitionId, actorId, roundId) }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { commands.closeRound(any()) }
    }

    @Test
    fun `closing an already closed round does not reload assignments`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val details =
            mockk<JudgingRoundDetailsRepository> {
                every { round(competitionId, roundId, includePanelMembers = true) } returns
                    judgingRound(roundId, emptyList(), closed = true)
            }
        val assignments = mockk<JudgingAssignmentRepository>(relaxed = true)
        val commands = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val service = service(details, mockk(relaxed = true), assignments, commands)

        service.closeRound(competitionId, actorId, roundId)

        verify(exactly = 0) { assignments.findAllByRoundId(any()) }
        verify(exactly = 0) { commands.closeRound(any()) }
    }

    private fun service(
        details: JudgingRoundDetailsRepository,
        entries: BeerEntryRepository,
        assignments: JudgingAssignmentRepository,
        commands: JudgingRoundCommandRepository,
    ) = JudgingRoundClosingService(
        competitionAccess =
            mockk {
                every { manageableCompetition(any(), any()) } returns mockk<Competition>()
            },
        statusPolicy = mockk(relaxed = true),
        roundCommands = commands,
        roundDetails = details,
        entries = entries,
        assignments = assignments,
    )

    private fun judgingRound(
        roundId: UUID,
        entryIds: List<UUID>,
        closed: Boolean = false,
    ) = no.bryggerkonkurranse.model.JudgingRound(
        id = roundId,
        siteId = UUID.randomUUID(),
        stage = no.bryggerkonkurranse.model.JudgingStage.PRELIMINARY,
        name = "Round",
        closed = closed,
        entryIds = entryIds,
    )
}
