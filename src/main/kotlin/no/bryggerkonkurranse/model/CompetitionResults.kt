package no.bryggerkonkurranse.model

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class RankedBeerResult(
    val entryId: UUID,
    val rank: Int,
    val name: String,
    val style: BeerEntryStyle,
    val averageScore: Double,
    val reviewCount: Int,
    val judgingStage: JudgingStage?,
    val breweryName: String?,
)

data class CompetitionResultsPreview(
    val results: List<RankedBeerResult>,
    val unscoredEntries: Int,
    val pendingReviews: Int,
    val rounds: List<RoundResultsPreview>,
)

data class RoundResultsPreview(
    val id: UUID,
    val name: String,
    val stage: JudgingStage,
    val closed: Boolean,
    val results: List<RankedBeerResult>,
)

data class PublishedCompetitionResults(
    val publishedAt: Instant?,
    val results: List<RankedBeerResult>,
    val unscoredEntries: Int,
    val myResults: List<OwnBeerResult>,
    val hasJudgeSheets: Boolean = false,
    val closedRounds: List<ClosedRoundResults> = emptyList(),
    val categoryReviews: List<OwnBeerResult> = emptyList(),
    val publishedRounds: List<PublishedRoundResults> = emptyList(),
)

data class PublishedRoundResults(
    val id: String,
    val name: String,
    val stage: JudgingStage?,
    val results: List<RankedBeerResult>,
    val myResults: List<OwnBeerResult>,
    val categoryReviews: List<OwnBeerResult>,
)

data class ClosedRoundResults(
    val roundId: UUID,
    val roundName: String,
    val stage: JudgingStage,
    val results: List<RankedBeerResult>,
    val myResults: List<OwnBeerResult>,
    val categoryReviews: List<OwnBeerResult> = emptyList(),
)

data class OwnBeerResult(val result: RankedBeerResult, val reviews: List<PublishedJudgeReview>)

data class PublishedJudgeReview(
    val score: Int,
    val feedback: String?,
    val roundName: String?,
    val sheet: CompletedJudgeSheet?,
    val date: LocalDate?,
    val judgeLabel: String,
)
