package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.CompetitionResultRowRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import java.util.UUID

class PublishedCompetitionRoundResultsPageServiceTest {
    @Test
    fun `normalizes round page query and maps calculated round rank and average`() {
        val competitionId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val rowId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val row =
            mockk<CompetitionResultRow> {
                every { id } returns rowId
                every { this@mockk.entryId } returns entryId
                every { entryName } returns "Amber"
                every { placing } returns 1
                every { averageScore } returns 40.0
                every { reviewCount } returns 2
                every { style } returns
                    RegisteredBeerStyle(UUID.randomUUID(), UUID.randomUUID(), "Guide", "2026", 1, "Ale", "A", "Amber ale")
                every { judgingStage } returns JudgingStage.PRELIMINARY
                every { breweryName } returns "Brewery"
            }
        val projection =
            mockk<CompetitionResultRowRepository.RoundResultProjection> {
                every { this@mockk.rowId } returns rowId.toString()
                every { ranking } returns 3L
                every { averageScore } returns 42.25
                every { reviewCount } returns 4L
            }
        val repository = mockk<CompetitionResultRowRepository>()
        val pageable = slot<Pageable>()
        every { repository.findRoundResultPage(competitionId, roundId.toString(), "amber", "score", true, capture(pageable)) } returns
            PageImpl(
                listOf(projection),
                org.springframework.data.domain.PageRequest
                    .of(0, 100),
                1,
            )
        every { repository.findAllById(listOf(rowId)) } returns listOf(row)
        val service =
            PublishedCompetitionRoundResultsPageService(
                competitionAccess =
                    mockk {
                        every { visibleCompetition(competitionId, actorId) } returns VisibleCompetitionContext(mockk(), mockk())
                    },
                resultRows = repository,
            )

        val result = service.getPublishedRoundPage(competitionId, roundId, actorId, -1, 150, " amber ", "score", "DESC")

        assertEquals(0, pageable.captured.pageNumber)
        assertEquals(100, pageable.captured.pageSize)
        assertEquals(entryId, result.items.single().entryId)
        assertEquals(3, result.items.single().rank)
        assertEquals(42.25, result.items.single().averageScore)
        assertEquals(4, result.items.single().reviewCount)
        verify(exactly = 1) { repository.findRoundResultPage(competitionId, roundId.toString(), "amber", "score", true, any()) }
    }
}
