package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import java.util.UUID

class CompetitionResultRowFactoryTest {
    @Test
    fun `maps ranked beer and its reviews into a publication row`() {
        val publication = mockk<CompetitionResultPublication>()
        val entryId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val style = mockk<RegisteredBeerStyle>()
        val brewer =
            mockk<User> {
                every { id } returns brewerId
                every { breweryDisplayName() } returns "Example brewery"
            }
        val entry =
            mockk<BeerEntry> {
                every { id } returns entryId
                every { name } returns "Amber"
                every { this@mockk.style } returns style
                every { this@mockk.brewer } returns brewer
            }
        val reviews = listOf(PublishedReview(40, "Clean"), PublishedReview(42, "Balanced"))
        val scored = ScoredBeer(entry, JudgingStage.CATEGORY_FINAL, reviews, reviews)

        val result = CompetitionResultRowFactory().create(publication, listOf(RankedBeer(2, scored))).single()

        assertSame(publication, result.publication)
        assertEquals(entryId, result.entryId)
        assertEquals(brewerId, result.brewerId)
        assertEquals(2, result.placing)
        assertEquals("Amber", result.entryName)
        assertEquals(41.0, result.averageScore)
        assertEquals(2, result.reviewCount)
        assertSame(style, result.style)
        assertEquals(JudgingStage.CATEGORY_FINAL, result.judgingStage)
        assertEquals("Example brewery", result.breweryName)
        assertEquals(reviews, result.reviews)
    }
}
