package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toModel
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.RankedBeerResult
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ResultsRankingService {
    internal fun rank(
        judgingRounds: List<JudgingRound>,
        allBeers: List<BeerEntry>,
        eligibility: JudgingEligibility,
        judgeNumbers: Map<UUID, Int>,
    ): Ranking {
        val rounds = judgingRounds.associateBy { it.id }
        val assignmentsByEntry = assignmentsByEntry(allBeers)
        val beers = allBeers.filter { it.disqualificationComment == null }
        val scoredBeers =
            beers.mapNotNull { beer ->
                val assignments = assignmentsByEntry[checkNotNull(beer.id)].orEmpty()
                val completed =
                    assignments.filter { assignment ->
                        assignment.score != null && rounds[assignment.roundId]?.closed == true &&
                            !eligibility.ineligibleForAssignment(
                                checkNotNull(beer.id),
                                assignment.roundId,
                                checkNotNull(assignment.judge.id),
                            )
                    }
                if (completed.isEmpty()) return@mapNotNull null
                val stage = completed.mapNotNull { rounds[it.roundId]?.stage }.maxOrNull()
                val reviews =
                    completed.map { assignment ->
                        assignment.toPublishedReview(round = rounds.getValue(assignment.roundId), judgeNumbers = judgeNumbers)
                    }
                val rankingReviews =
                    completed
                        .zip(reviews)
                        .filter { [assignment, _] ->
                            rounds[assignment.roundId]?.stage == stage
                        }.map { it.second }
                ScoredBeer(entry = beer, stage = stage, reviews = reviews, rankingReviews = rankingReviews)
            }
        return Ranking(
            rankedBeers(beers = scoredBeers),
            beers.size - scoredBeers.size,
            beers.sumOf { beer -> assignmentsByEntry[checkNotNull(beer.id)].orEmpty().count { it.score == null } },
        )
    }

    internal fun scoreRound(
        round: JudgingRound,
        beers: List<BeerEntry>,
        eligibility: JudgingEligibility,
        judgeNumbers: Map<UUID, Int>,
    ): List<ScoredBeer> {
        val byEntry = assignmentsByEntry(beers)
        return beers.mapNotNull { beer ->
            val id = checkNotNull(beer.id)
            val reviews =
                byEntry[id]
                    .orEmpty()
                    .filter {
                        it.roundId == round.id && it.score != null &&
                            !eligibility.ineligibleForAssignment(entryId = id, roundId = round.id, judgeId = checkNotNull(it.judge.id))
                    }.map { it.toPublishedReview(round = round, judgeNumbers = judgeNumbers) }
            if (reviews.isEmpty()) null else ScoredBeer(entry = beer, stage = round.stage, reviews = reviews, rankingReviews = reviews)
        }
    }

    private fun assignmentsByEntry(beers: List<BeerEntry>) =
        beers.associate {
            checkNotNull(it.id) to
                it.judgingAssignments.sortedBy { a -> a.id }
        }

    private fun JudgingAssignment.toPublishedReview(
        round: JudgingRound,
        judgeNumbers: Map<UUID, Int>,
    ) = PublishedReview(
        checkNotNull(score),
        feedback,
        round.name,
        sheet,
        reviewDate,
        round.id,
        round.stage,
        judge.displayName,
        judgeNumbers[judge.id],
    )

    internal fun rankedBeers(beers: List<ScoredBeer>): List<RankedBeer> {
        val sorted =
            beers.sortedWith { a, b ->
                b.compareRank(a).takeIf { it != 0 }
                    ?: checkNotNull(a.entry.id).compareTo(checkNotNull(b.entry.id))
            }
        var position = 0
        return sorted.mapIndexed { index, scored ->
            if (index == 0 ||
                scored.compareRank(sorted[index - 1]) != 0
            ) {
                position = index + 1
            }
            RankedBeer(position = position, scored = scored)
        }
    }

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
        private val score = ReviewScore(rankingReviews)

        fun compareRank(other: ScoredBeer): Int {
            val order = (stage?.ordinal ?: -1).compareTo(other.stage?.ordinal ?: -1)
            return if (order !=
                0
            ) {
                order
            } else {
                score.compareTo(other.score)
            }
        }

        fun displayAverage() = score.displayAverage()
    }

    private class ReviewScore(
        reviews: List<PublishedReview>,
    ) : Comparable<ReviewScore> {
        val count = reviews.size
        private val total = reviews.sumOf { it.score.toLong() }

        override fun compareTo(other: ReviewScore) = (total * other.count).compareTo(other.total * count)

        fun displayAverage(): Double {
            val hundredths = (total * 100 + count / 2) / count
            return hundredths / 100.0
        }
    }
}
