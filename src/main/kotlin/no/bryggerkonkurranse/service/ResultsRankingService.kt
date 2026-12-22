package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingRound
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ResultsRankingService(
    private val positions: BeerRankingPositionService,
) {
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
            positions.rank(beers = scoredBeers),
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

}
