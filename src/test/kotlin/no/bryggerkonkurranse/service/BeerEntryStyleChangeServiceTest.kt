package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class BeerEntryStyleChangeServiceTest {
    private val entries = mockk<BeerEntryRepository>()
    private val styles = mockk<BeerEntryStyleService>()
    private val submissions = mockk<BeerEntrySubmissionService>()
    private val measurements = mockk<BeerEntryMeasurementService>()
    private val eligibility = mockk<BeerEntryJudgeEligibilityService>()
    private val rounds = mockk<JudgingRoundDetailsRepository>()
    private val sites = mockk<JudgingSiteCommandRepository>()
    private val service = BeerEntryStyleChangeService(entries, styles, submissions, measurements, eligibility, rounds, sites)

    @Test
    fun `rejects changing style after entry has been scheduled`() {
        val entryId = UUID.randomUUID()
        every { entries.entryIsScheduled(entryId) } returns true

        val error =
            assertThrows(ResponseStatusException::class.java) {
                service.changeStyle(
                    entry = mockk(relaxed = true),
                    competition = mockk(),
                    competitionId = UUID.randomUUID(),
                    brewerId = UUID.randomUUID(),
                    entryId = entryId,
                    body = BeerEntryWrite(name = "New name", styleId = UUID.randomUUID()),
                )
            }

        assertEquals(HttpStatus.CONFLICT, error.statusCode)
        verify(exactly = 0) { rounds.rounds(any(), any()) }
        verify(exactly = 0) { styles.resolveStyle(any(), any(), any()) }
    }

    @Test
    fun `rejects changing style after judging has advanced`() {
        val competitionId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val entry = mockk<BeerEntry>()
        every { entries.entryIsScheduled(entryId) } returns false
        every { rounds.rounds(competitionId, includePanelMembers = false) } returns listOf(round(JudgingStage.CATEGORY_FINAL))

        val error =
            assertThrows(ResponseStatusException::class.java) {
                service.changeStyle(
                    entry = entry,
                    competition = competition(JudgingStage.CATEGORY_FINAL, JudgingStage.OVERALL_FINAL),
                    competitionId = competitionId,
                    brewerId = UUID.randomUUID(),
                    entryId = entryId,
                    body = BeerEntryWrite(name = "New name", styleId = UUID.randomUUID()),
                )
            }

        assertEquals(HttpStatus.CONFLICT, error.statusCode)
        verify(exactly = 0) { styles.resolveStyle(any(), any(), any()) }
    }

    private fun competition(vararg stages: JudgingStage) =
        Competition(organizer = null, name = "Test", eventDate = null, description = null).apply {
            configureStages(stages.toList(), preliminaryAdvances = 5, categoryFinalAdvances = 3)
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
