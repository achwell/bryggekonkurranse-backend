package no.bryggerkonkurranse.model

data class OwnBeerResult(
    val result: RankedBeerResult,
    val reviews: List<PublishedJudgeReview>,
)
