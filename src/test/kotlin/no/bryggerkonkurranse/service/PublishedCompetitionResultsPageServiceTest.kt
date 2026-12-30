package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.CompetitionResultRowRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import java.util.UUID

class PublishedCompetitionResultsPageServiceTest {
    @Test
    fun `normalizes page query and maps result rows`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val rowId = UUID.randomUUID()
        val row =
            mockk<CompetitionResultRow> {
                every { id } returns rowId
                every { entryId } returns UUID.randomUUID()
                every { entryName } returns "Hop beer"
                every { placing } returns 2
                every { averageScore } returns 41.5
                every { reviewCount } returns 3
                every { judgingStage } returns JudgingStage.CATEGORY_FINAL
                every { breweryName } returns "Example brewery"
                every { style } returns
                    RegisteredBeerStyle(UUID.randomUUID(), UUID.randomUUID(), "Guide", "2026", 1, "Lager", "A", "Pale lager")
            }
        val rows = mockk<CompetitionResultRowRepository>()
        val pageable = slot<Pageable>()
        every { rows.findResultIdsPage(competitionId, "hop", "rank", true, capture(pageable)) } returns
            PageImpl(
                listOf(rowId),
                org.springframework.data.domain.PageRequest
                    .of(0, 100),
                121,
            )
        every { rows.findAllById(listOf(rowId)) } returns listOf(row)
        val publications =
            mockk<CompetitionResultRepository> {
                every { findByCompetitionId(competitionId) } returns mockk<CompetitionResultPublication>()
            }
        val service = service(competitionId, actorId, publications, rows)

        (val items, val totalItems) = service.getPublishedPage(competitionId, actorId, -2, 200, " hop ", "unsupported", "DESC")

        assertEquals(0, pageable.captured.pageNumber)
        assertEquals(100, pageable.captured.pageSize)
        assertEquals(1, items.size)
        assertEquals("Hop beer", items.single().name)
        assertEquals(2, items.single().rank)
        assertEquals(41.5, items.single().averageScore)
        assertEquals(3, items.single().reviewCount)
        assertEquals(121, totalItems)
        verify { rows.findResultIdsPage(competitionId, "hop", "rank", true, any()) }
    }

    @Test
    fun `returns an empty page when results have not been published`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val rows = mockk<CompetitionResultRowRepository>()
        val publications =
            mockk<CompetitionResultRepository> {
                every { findByCompetitionId(competitionId) } returns null
            }
        val service = service(competitionId, actorId, publications, rows)

        (val items, val page, val size, val totalItems, val totalPages) =
            service
                .getPublishedPage(competitionId, actorId, -1, 0, "", "rank", "asc")

        assertEquals(0, page)
        assertEquals(1, size)
        assertEquals(0, totalItems)
        assertEquals(0, totalPages)
        assertEquals(emptyList<Any>(), items)
        verify(exactly = 0) { rows.findResultIdsPage(any(), any(), any(), any(), any()) }
    }

    private fun service(
        competitionId: UUID,
        actorId: UUID,
        publications: CompetitionResultRepository,
        rows: CompetitionResultRowRepository,
    ) = PublishedCompetitionResultsPageService(
        competitionAccess =
            mockk {
                every { visibleCompetition(competitionId, actorId) } returns VisibleCompetitionContext(mockk(), mockk())
            },
        publications = publications,
        resultRows = rows,
    )
}
