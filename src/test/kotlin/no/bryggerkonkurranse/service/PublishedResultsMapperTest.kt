package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.mapper.PublishedResultsMapper
import no.bryggerkonkurranse.mapper.PublishedRoundResultsMapper
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

class PublishedResultsMapperTest {
    @Test
    fun `maps rows in placing order and includes only own and shared category reviews`() {
        val brewer = UUID.randomUUID()
        val otherBrewer = UUID.randomUUID()
        val sharedVersion = UUID.randomUUID()
        val privateVersion = UUID.randomUUID()
        val competition = Competition(null, "Test", null, null, shareCategoryReviews = true)
        val publication = CompetitionResultPublication(competition, Instant.parse("2026-01-01T00:00:00Z"), 0)
        val own = row(publication, brewer, 2, "Own", sharedVersion, 4)
        own.reviews += PublishedReview(40, "own feedback", "Category", roundStage = JudgingStage.CATEGORY_FINAL)
        val shared = row(publication, otherBrewer, 1, "Shared", sharedVersion, 4)
        shared.reviews += PublishedReview(38, "shared feedback", "Category", roundStage = JudgingStage.CATEGORY_FINAL)
        val hidden = row(publication, otherBrewer, 3, "Hidden", privateVersion, 7)
        hidden.reviews += PublishedReview(35, "private feedback", "Other", roundStage = JudgingStage.CATEGORY_FINAL)
        hidden.disqualified = true
        val privateCategory = row(publication, otherBrewer, 4, "Private category", privateVersion, 7)
        privateCategory.reviews += PublishedReview(36, "not shared", "Private", roundStage = JudgingStage.CATEGORY_FINAL)
        publication.rows.addAll(listOf(own, shared, hidden, privateCategory))

        (val results, val ownEntryIds, val hasJudgeSheets, val publishedRounds) =
            PublishedResultsMapper(PublishedRoundResultsMapper())
                .toModel(publication, brewer, setOf(JudgingCategory(sharedVersion, 4)))

        assertEquals(listOf("Shared", "Own", "Private category"), results.map { it.name })
        assertEquals(listOf(own.entryId), ownEntryIds)
        assertEquals(2, publishedRounds.size)
        assertEquals(
            listOf("Own"),
            publishedRounds
                .first { it.name == "Category" }
                .myResults
                .map { it.result.name },
        )
        assertEquals(
            listOf("Shared"),
            publishedRounds
                .first { it.name == "Category" }
                .categoryReviews
                .map { it.result.name },
        )
        assertTrue(
            publishedRounds
                .first { it.name == "Private" }
                .categoryReviews
                .isEmpty(),
        )
        assertTrue(!hasJudgeSheets)
    }

    private fun row(
        publication: CompetitionResultPublication,
        brewer: UUID,
        placing: Int,
        name: String,
        version: UUID,
        category: Int,
    ) = CompetitionResultRow(
        publication,
        UUID.randomUUID(),
        brewer,
        placing,
        name,
        38.0,
        1,
        RegisteredBeerStyle(UUID.randomUUID(), version, "Guide", "v1", category, "Category", "A", "Ale"),
        JudgingStage.CATEGORY_FINAL,
    )
}
