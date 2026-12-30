package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class BeerEntryJudgeEligibilityServiceTest {
    private val entries = mockk<BeerEntryRepository>()
    private val assignments = mockk<JudgingAssignmentRepository>()
    private val service = BeerEntryJudgeEligibilityService(entries, assignments)

    @Test
    fun `allows entry when brewer has no judging assignments`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        every { assignments.findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, brewerId) } returns emptyList()

        assertDoesNotThrow {
            service.requireNoConflict(competitionId, brewerId, JudgingCategory(UUID.randomUUID(), 1), emptyList())
        }
        verify(exactly = 0) { entries.findAllByCompetitionIdOrderByNameAscIdAsc(any()) }
    }

    @Test
    fun `rejects judging assignment in the same category`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val entry = mockk<BeerEntry>()
        val assignment = mockk<JudgingAssignment>()
        every { assignment.entry } returns entry
        every { assignment.roundId } returns roundId
        every { entry.id } returns UUID.randomUUID()
        every { entry.catalogStyle.category.version.id } returns versionId
        every { entry.catalogStyle.category.number } returns 3
        every { entry.brewer.id } returns UUID.randomUUID()
        every { assignments.findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, brewerId) } returns listOf(assignment)
        every { entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId) } returns listOf(entry)

        val error =
            assertThrows(ResponseStatusException::class.java) {
                service.requireNoConflict(competitionId, brewerId, JudgingCategory(versionId, 3), emptyList())
            }

        assertEquals(409, error.statusCode.value())
    }
}
