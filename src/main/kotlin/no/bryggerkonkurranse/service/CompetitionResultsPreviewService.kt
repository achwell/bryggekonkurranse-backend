package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundQueryRepository
import no.bryggerkonkurranse.model.CompetitionResultsPreview
import no.bryggerkonkurranse.model.RoundResultsPreview
import no.bryggerkonkurranse.repository.BeerEntryRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionResultsPreviewService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val entries: BeerEntryRepository,
    private val roundQueries: JudgingRoundQueryRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val ranking: ResultsRankingService,
) {
    fun preview(
        competitionId: UUID,
        actorId: UUID,
    ): CompetitionResultsPreview {
        competitionAccess.manageableCompetition(id = competitionId, actorId = actorId, lock = false)
        val rounds = roundDetailRepository.rounds(competitionId, includePanelMembers = false)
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
