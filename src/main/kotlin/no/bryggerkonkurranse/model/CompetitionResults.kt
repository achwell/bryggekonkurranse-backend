package no.bryggerkonkurranse.model

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class RankedBeerResult(
    val entryId: UUID,
    val rank: Int,
    val name: String,
    val style: BeerEntryStyle,
    val averageScore: BigDecimal,
    val reviewCount: Int,
    val judgingStage: JudgingStage?,
    val breweryName: String?,
)

data class CompetitionResultsPreview(
    val results: List<RankedBeerResult>,
    val unscoredEntries: Int,
    val pendingReviews: Int,
)

data class PublishedCompetitionResults(
    val publishedAt: Instant?,
    val results: List<RankedBeerResult>,
    val unscoredEntries: Int,
    val myResults: List<OwnBeerResult>,
    val hasJudgeSheets: Boolean = false,
)

data class OwnBeerResult(val result: RankedBeerResult, val reviews: List<PublishedJudgeReview>)

data class PublishedJudgeReview(val score: Int, val feedback: String?, val roundName: String?, val sheet: CompletedJudgeSheet?, val date: LocalDate?)
