package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.CompetitionResultsPreview
import no.bryggerkonkurranse.model.RoundResultsPreview
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionResultsPreviewService(
    private val competitionService: CompetitionService,
    private val entries: BeerEntryRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val ranking: ResultsRankingService,
) {
    fun preview(
        competitionId: UUID,
        actorId: UUID,
    ): CompetitionResultsPreview {
        competitionService.manageableCompetition(id = competitionId, actorId = actorId, lock = false)
        val rounds = judgingPlan.rounds(competitionId, includePanelMembers = false)
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        val eligibility = JudgingEligibility(entries = beers, rounds = rounds)
        val (ranked, unscored, pending) =
            ranking.rank(judgingRounds = rounds, allBeers = beers, eligibility = eligibility, judgeNumbers = emptyMap())
        val activeBeers = beers.filter { it.disqualificationComment == null }
        return CompetitionResultsPreview(
            results = ranked.map { it.toModel() },
            unscoredEntries = unscored,
            pendingReviews = pending,
            rounds =
                rounds.map { round ->
                    RoundResultsPreview(
                        id = round.id,
                        name = round.name,
                        stage = round.stage,
                        closed = round.closed,
                        results =
                            ranking
                                .rankedBeers(
                                    ranking
                                        .scoreRound(
                                            round = round,
                                            beers = activeBeers,
                                            eligibility = eligibility,
                                            judgeNumbers = emptyMap(),
                                        ),
                                ).map { it.toModel() },
                    )
                },
        )
    }
}
