package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

class BeerRankingPositionServiceTest {
    @Test
    fun `orders equal ranked beers by id while keeping the shared position`() {
        val firstId = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val secondId = UUID.fromString("00000000-0000-0000-0000-000000000002")
        val score = listOf(PublishedReview(40, null))
        val first = ScoredBeer(mockk<BeerEntry> { every { id } returns firstId }, JudgingStage.CATEGORY_FINAL, score, score)
        val second = ScoredBeer(mockk<BeerEntry> { every { id } returns secondId }, JudgingStage.CATEGORY_FINAL, score, score)

        val ranked = BeerRankingPositionService().rank(listOf(second, first))

        assertEquals(listOf(firstId, secondId), ranked.map { it.scored.entry.id })
        assertEquals(listOf(1, 1), ranked.map { it.position })
    }
}
