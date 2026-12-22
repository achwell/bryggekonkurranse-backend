package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.service.JudgingCategory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

class PublishedRoundResultsMapperTest {
    @Test
    fun `assigns the same round rank to entries with equal average scores`() {
        val versionId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val publication = CompetitionResultPublication(Competition(null, "Test", null, null), Instant.EPOCH, 0)
        val first = row(publication, UUID.randomUUID(), versionId, 40, 42, roundId)
        val second = row(publication, UUID.randomUUID(), versionId, 41, 41, roundId)

        val rounds =
            PublishedRoundResultsMapper().toModels(
                rows = listOf(first, second),
                brewerId = null,
                sharedCategories = setOf(JudgingCategory(versionId, 1)),
                showJudgeNames = false,
                includeResults = true,
            )

        assertEquals(listOf(1, 1), rounds.single().results.map { it.rank })
        assertEquals(listOf(41.0, 41.0), rounds.single().results.map { it.averageScore })
        assertEquals(2, rounds.single().resultCount)
    }

    private fun row(
        publication: CompetitionResultPublication,
        brewerId: UUID,
        versionId: UUID,
        firstScore: Int,
        secondScore: Int,
        roundId: UUID,
    ) =
        CompetitionResultRow(
            publication = publication,
            entryId = UUID.randomUUID(),
            brewerId = brewerId,
            placing = 1,
            entryName = "Entry",
            averageScore = 41.0,
            reviewCount = 2,
            style = RegisteredBeerStyle(UUID.randomUUID(), versionId, "Guide", "v1", 1, "Lager", "A", "Ale"),
            judgingStage = JudgingStage.CATEGORY_FINAL,
        ).apply {
            reviews += PublishedReview(firstScore, null, "Final", roundId = roundId, roundStage = JudgingStage.CATEGORY_FINAL)
            reviews += PublishedReview(secondScore, null, "Final", roundId = roundId, roundStage = JudgingStage.CATEGORY_FINAL)
        }
}
