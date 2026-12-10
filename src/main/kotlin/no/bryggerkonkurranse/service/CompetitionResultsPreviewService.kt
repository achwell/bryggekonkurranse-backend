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
        competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val rounds = judgingPlan.rounds(competitionId)
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        val eligibility = JudgingEligibility(beers, rounds)
        val (ranked, unscored, pending) = ranking.rank(rounds, beers, eligibility, emptyMap())
        val activeBeers = beers.filter { it.disqualificationComment == null }
        return CompetitionResultsPreview(
            ranked.map { it.toModel() },
            unscored,
            pending,
            rounds.map { round ->
                RoundResultsPreview(
                    round.id,
                    round.name,
                    round.stage,
                    round.closed,
                    ranking.rankedBeers(ranking.scoreRound(round, activeBeers, eligibility, emptyMap())).map { it.toModel() },
                )
            },
        )
    }
}
