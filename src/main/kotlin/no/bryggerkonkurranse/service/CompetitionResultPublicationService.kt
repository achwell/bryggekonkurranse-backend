package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.UUID

@Service
class CompetitionResultPublicationService(
    private val competitionService: CompetitionService,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val ranking: ResultsRankingService,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun publish(
        competitionId: UUID,
        actorId: UUID,
    ) {
        val competition = competitionService.manageableCompetition(id = competitionId, actorId = actorId)
        competitionService.requireCompetitionStatus(competition, CompetitionStatus.JUDGING)
        val rounds = judgingPlan.rounds(competitionId, includePanelMembers = false)
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        val (ranked, unscored) =
            ranking.rank(
                judgingRounds = rounds,
                allBeers = beers,
                eligibility = JudgingEligibility(entries = beers, rounds = rounds),
                judgeNumbers = judgingPlan.judgeNumbers(competitionId),
            )
        if (ranked.isEmpty()) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompletedReviewRequired"))
        }

        val now = Instant.now()
        val publication =
            publications.findWithRowsByCompetitionId(competitionId)
                ?: CompetitionResultPublication(competition = competition, publishedAt = now, unscoredEntries = unscored)

        // Clear the previous edition before reusing its entry IDs within the publication.
        if (publication.id != null) {
            publication.rows.clear()
            publications.flush()
        }
        publication.publishedAt = now
        publication.unscoredEntries = unscored
        publication.rows.addAll(
            ranked.map { (position, scored) ->
                val entry = scored.entry
                CompetitionResultRow(
                    publication = publication,
                    entryId = checkNotNull(entry.id),
                    brewerId = checkNotNull(entry.brewer.id),
                    placing = position,
                    entryName = entry.name,
                    averageScore = scored.displayAverage(),
                    reviewCount = scored.rankingReviews.size,
                    style = entry.style,
                    judgingStage = scored.stage,
                    breweryName = entry.brewer.breweryDisplayName(),
                ).apply { reviews.addAll(scored.reviews) }
            },
        )
        publications.saveAndFlush(publication)
    }
}
