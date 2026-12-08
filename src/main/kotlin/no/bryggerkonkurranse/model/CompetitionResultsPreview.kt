package no.bryggerkonkurranse.model

data class CompetitionResultsPreview(
    val results: List<RankedBeerResult>,
    val unscoredEntries: Int,
    val pendingReviews: Int,
    val rounds: List<RoundResultsPreview>,
)
