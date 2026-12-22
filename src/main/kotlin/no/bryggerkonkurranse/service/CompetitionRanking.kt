package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.mapper.toModel
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.RankedBeerResult

data class Ranking(
    val ranked: List<RankedBeer>,
    val unscored: Int,
    val pending: Int,
)

data class RankedBeer(
    val position: Int,
    val scored: ScoredBeer,
) {
    fun toModel() =
        RankedBeerResult(
            checkNotNull(scored.entry.id),
            position,
            scored.entry.name,
            scored.entry.style.toModel(),
            scored.displayAverage(),
            scored.rankingReviews.size,
            scored.stage,
            scored.entry.brewer.breweryDisplayName(),
        )
}

data class ScoredBeer(
    val entry: BeerEntry,
    val stage: JudgingStage?,
    val reviews: List<PublishedReview>,
    val rankingReviews: List<PublishedReview>,
) {
    private val score = ReviewScore(rankingReviews.map { it.score })

    fun compareRank(other: ScoredBeer): Int {
        val order = (stage?.ordinal ?: -1).compareTo(other.stage?.ordinal ?: -1)
        return if (order != 0) order else score.compareTo(other.score)
    }

    fun displayAverage() = score.average()
}
