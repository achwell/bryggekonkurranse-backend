package no.bryggerkonkurranse.model

import java.util.UUID

data class ClosedRoundResults(
    val roundId: UUID,
    val roundName: String,
    val stage: JudgingStage,
    val results: List<RankedBeerResult>,
    val myResults: List<OwnBeerResult>,
    val categoryReviews: List<OwnBeerResult> = emptyList(),
)
