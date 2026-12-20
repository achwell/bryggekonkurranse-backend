package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundQueryRepository
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.ClosedRoundResults
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OwnBeerResult
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class ClosedRoundResultsService(
    private val entries: BeerEntryRepository,
    private val roundQueries: JudgingRoundQueryRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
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
        val rounds = roundDetailRepository.rounds(competitionId, includePanelMembers = false)
        val closedRounds = rounds.filter { (val id, val closed) -> closed && id.toString() !in publishedRoundIds }
        if (closedRounds.isEmpty()) return emptyList()
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        val eligibility = JudgingEligibility(entries = beers, rounds = rounds)
        val activeBeers = beers.filter { it.disqualificationComment == null }
        val visibleBeers = activeBeers.filter { it.catalogStyle.category() in categories }
        val judgeNumbers = judgeNumbers.judgeNumbers(competitionId)
        return closedRounds.mapNotNull { round ->
            val eligible = if (round.stage == JudgingStage.OVERALL_FINAL) activeBeers else visibleBeers
            val ranked =
                ranking.rankedBeers(
                    ranking.scoreRound(round = round, beers = eligible, eligibility = eligibility, judgeNumbers = judgeNumbers),
                )
            if (ranked.isEmpty()) return@mapNotNull null
            val [own, other] = ranked.partition { it.scored.entry.brewer.id == brewerId }
            ClosedRoundResults(
                roundId = round.id,
                roundName = round.name,
                stage = round.stage,
                results = ranked.map { it.toModel() },
                myResults = own.map { it.toOwnResult(showJudgeNames = showJudgeNames) },
                categoryReviews =
                    if (shareCategoryReviews) {
                        other
                            .filter {
                                it.scored.entry.catalogStyle
                                    .category() in categories
                            }.map { it.toOwnResult(showJudgeNames = showJudgeNames) }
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
                    score = review.score,
                    feedback = review.feedback,
                    roundName = review.roundName,
                    sheet = review.sheet,
                    date = review.sheet?.date ?: review.reviewDate,
                    judgeLabel =
                        review.judgeLabel(showJudgeNames = showJudgeNames, fallbackNumber = index + 1) {
                            backendText("backendPdfAnonymous", "number" to it)
                        },
                )
            },
        )
}
