package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale
import java.util.UUID

class CompetitionJudgeSheetDownloadServiceTest {
    @Test
    fun `includes only non disqualified rows with sheets ordered by placing`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val competition =
            mockk<Competition> {
                every { name } returns "Competition"
                every { showJudgeNames } returns true
            }
        val first = row(placing = 1, hasSheet = true)
        val second = row(placing = 2, hasSheet = true)
        val withoutSheet = row(placing = 3, hasSheet = false)
        val disqualified = row(placing = 4, hasSheet = true, disqualified = true)
        val publication =
            mockk<CompetitionResultPublication> {
                every { rows } returns mutableListOf(second, disqualified, withoutSheet, first)
            }
        val access =
            mockk<CompetitionAccessService> {
                every { manageableCompetition(competitionId, actorId, false) } returns competition
            }
        val publications =
            mockk<CompetitionResultRepository> {
                every { findWithRowsByCompetitionId(competitionId) } returns publication
            }
        val groups = slot<List<JudgeSheetGroup>>()
        val pdf =
            mockk<JudgeSheetPdf> {
                every { render("Competition", capture(groups), Locale.ENGLISH) } returns byteArrayOf(1, 2, 3)
            }
        val service = CompetitionJudgeSheetDownloadService(access, publications, pdf)

        val result = service.downloadCompetitionJudgeSheets(competitionId, actorId, Locale.ENGLISH)

        assertEquals(listOf(first.entryId, second.entryId), groups.captured.map { it.entryId })
        assertEquals(listOf(true, true), groups.captured.map { it.showJudgeNames })
        assertEquals(byteArrayOf(1, 2, 3).toList(), result.toList())
        verify { access.manageableCompetition(competitionId, actorId, false) }
    }

    private fun row(
        placing: Int,
        hasSheet: Boolean,
        disqualified: Boolean = false,
    ): CompetitionResultRow {
        val row = mockk<CompetitionResultRow>()
        every { row.entryId } returns UUID.randomUUID()
        every { row.placing } returns placing
        every { row.disqualified } returns disqualified
        every { row.style } returns
            RegisteredBeerStyle(UUID.randomUUID(), UUID.randomUUID(), "Style guide", "2026", 1, "Category", "A", "Style")
        every { row.reviews } returns
            if (hasSheet) mutableListOf(mockk<PublishedReview> { every { sheet } returns mockk() }) else mutableListOf()
        return row
    }
}
