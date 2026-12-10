package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.ClosedRoundResults
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OwnBeerResult
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class ClosedRoundResultsService(
    private val entries: BeerEntryRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val ranking: ResultsRankingService,
) {
    internal fun results(
        competitionId: UUID,
        brewerId: UUID,
        categories: Set<JudgingCategory>,
        shareCategoryReviews: Boolean,
        showJudgeNames: Boolean,
        publishedRoundIds: Set<String>,
    ): List<ClosedRoundResults> {
        val rounds = judgingPlan.rounds(competitionId)
        val closedRounds = rounds.filter { round -> round.closed && round.id.toString() !in publishedRoundIds }
        if (closedRounds.isEmpty()) return emptyList()
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        val eligibility = JudgingEligibility(beers, rounds)
        val activeBeers = beers.filter { it.disqualificationComment == null }
        val visibleBeers = activeBeers.filter { it.catalogStyle.category() in categories }
        val judgeNumbers = judgingPlan.judgeNumbers(competitionId)
        return closedRounds.mapNotNull { round ->
            val eligible = if (round.stage == JudgingStage.OVERALL_FINAL) activeBeers else visibleBeers
            val ranked = ranking.rankedBeers(ranking.scoreRound(round, eligible, eligibility, judgeNumbers))
            if (ranked.isEmpty()) return@mapNotNull null
            val (own, other) = ranked.partition { it.scored.entry.brewer.id == brewerId }
            ClosedRoundResults(
                round.id,
                round.name,
                round.stage,
                ranked.map { it.toModel() },
                own.map { it.toOwnResult(showJudgeNames) },
                if (shareCategoryReviews) {
                    other
                        .filter {
                            it.scored.entry.catalogStyle
                                .category() in categories
                        }.map { it.toOwnResult(showJudgeNames) }
                } else {
                    emptyList()
                },
            )
        }
    }

    private fun ResultsRankingService.RankedBeer.toOwnResult(showJudgeNames: Boolean) =
        OwnBeerResult(
            toModel(),
            scored.reviews.mapIndexed { index, review ->
                no.bryggerkonkurranse.model.PublishedJudgeReview(
                    review.score,
                    review.feedback,
                    review.roundName,
                    review.sheet,
                    review.sheet?.date ?: review.reviewDate,
                    review.judgeLabel(showJudgeNames, index + 1) { backendText("backendPdfAnonymous", "number" to it) },
                )
            },
        )
}
