package no.bryggerkonkurranse.model

data class PublishedRoundResults(
    val id: String,
    val name: String,
    val stage: JudgingStage?,
    val results: List<RankedBeerResult>,
    val myResults: List<OwnBeerResult>,
    val categoryReviews: List<OwnBeerResult>,
    val resultCount: Int = results.size,
)
