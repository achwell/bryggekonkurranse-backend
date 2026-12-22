package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ResultsRankingServiceTest {
    @Test
    fun `compares averages without rounding and prioritizes later stages`() {
        val beer = io.mockk.mockk<BeerEntry>(relaxed = true)
        val lowerAverage =
            ScoredBeer(
                beer,
                JudgingStage.CATEGORY_FINAL,
                listOf(PublishedReview(39, null), PublishedReview(40, null)),
                listOf(PublishedReview(39, null), PublishedReview(40, null)),
            )
        val higherAverage =
            ScoredBeer(
                beer,
                JudgingStage.CATEGORY_FINAL,
                listOf(PublishedReview(40, null), PublishedReview(40, null)),
                listOf(PublishedReview(40, null), PublishedReview(40, null)),
            )
        val overallFinal =
            ScoredBeer(
                beer,
                JudgingStage.OVERALL_FINAL,
                listOf(PublishedReview(30, null)),
                listOf(PublishedReview(30, null)),
            )

        assertEquals(-1, lowerAverage.compareRank(higherAverage))
        assertEquals(-1, higherAverage.compareRank(overallFinal))
        assertEquals(39.5, lowerAverage.displayAverage())
    }

    @Test
    fun `assigns tied beers the same rank`() {
        val firstId = java.util.UUID.randomUUID()
        val secondId = java.util.UUID.randomUUID()
        val firstBeer = io.mockk.mockk<BeerEntry> { io.mockk.every { id } returns firstId }
        val secondBeer = io.mockk.mockk<BeerEntry> { io.mockk.every { id } returns secondId }
        val score = listOf(PublishedReview(40, null))
        val first = ScoredBeer(firstBeer, JudgingStage.CATEGORY_FINAL, score, score)
        val second = ScoredBeer(secondBeer, JudgingStage.CATEGORY_FINAL, score, score)

        val ranked = BeerRankingPositionService().rank(listOf(first, second))

        assertEquals(listOf(1, 1), ranked.map { it.position })
        assertEquals(setOf(firstId, secondId), ranked.map { it.scored.entry.id }.toSet())
        assertTrue(ranked.all { it.scored.displayAverage() == 40.0 })
    }
}
