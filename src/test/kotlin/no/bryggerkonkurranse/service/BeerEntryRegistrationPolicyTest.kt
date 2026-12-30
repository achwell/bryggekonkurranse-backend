package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class BeerEntryRegistrationPolicyTest {
    private val policy = BeerEntryRegistrationPolicy(Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"), ZoneOffset.UTC))

    @Test
    fun `allows entry creation before judging has advanced`() {
        val competition = competition()
        val firstRound = round(JudgingStage.PRELIMINARY)

        assertDoesNotThrow { policy.requireRegistrationOpen(competition) }
        assertDoesNotThrow { policy.requireEntriesCanBeCreated(competition, listOf(firstRound)) }
    }

    @Test
    fun `rejects entry creation after judging advances`() {
        val competition = competition()
        val laterRound = round(JudgingStage.CATEGORY_FINAL)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                policy.requireEntriesCanBeCreated(competition, listOf(laterRound))
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
    }

    @Test
    fun `rejects registration when competition is outside registration status`() {
        val competition = competition().apply { status = CompetitionStatus.PLANNING }

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                policy.requireRegistrationOpen(competition)
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
    }

    private fun competition() =
        Competition(organizer = null, name = "Test", eventDate = null, description = null).apply {
            status = CompetitionStatus.REGISTRATION
            configureStages(listOf(JudgingStage.PRELIMINARY, JudgingStage.CATEGORY_FINAL), 5, 3)
        }

    private fun round(stage: JudgingStage) =
        JudgingRound(
            id = UUID.randomUUID(),
            siteId = UUID.randomUUID(),
            stage = stage,
            name = "Round",
            closed = false,
            entryIds = emptyList(),
        )
}
