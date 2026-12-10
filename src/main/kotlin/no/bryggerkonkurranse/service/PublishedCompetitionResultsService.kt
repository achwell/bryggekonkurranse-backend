package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class PublishedCompetitionResultsService(
    private val competitionService: CompetitionService,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val users: UserRepository,
    private val publishedResultsMapper: PublishedResultsMapper,
    private val closedRoundResultsService: ClosedRoundResultsService,
) {
    fun getPublished(
        competitionId: UUID,
        actorId: UUID,
    ): PublishedCompetitionResults {
        val competition = competitionService.visibleCompetition(competitionId, actorId)
        val publication = publications.findByCompetitionId(competitionId)
        val isBrewer =
            users
                .findById(actorId)
                .orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
                .roles
                .contains(Role.BREWER)
        val brewerId = actorId.takeIf { isBrewer }
        val categories = brewerId?.let { entrantCategories(competitionId, it) }.orEmpty()
        val sharedCategories = categories.takeIf { competition.shareCategoryReviews }.orEmpty()
        val published =
            publication?.let { publishedResultsMapper.toModel(it, brewerId, sharedCategories) }
                ?: PublishedCompetitionResults(null, emptyList(), 0)
        if (brewerId == null || categories.isEmpty()) return published
        return published.copy(
            closedRounds =
                closedRoundResultsService.results(
                    competitionId,
                    brewerId,
                    categories,
                    competition.shareCategoryReviews,
                    competition.showJudgeNames,
                    published.publishedRounds.map { it.id }.toSet(),
                ),
        )
    }

    private fun entrantCategories(
        competitionId: UUID,
        brewerId: UUID,
    ): Set<JudgingCategory> =
        entries.findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(competitionId, brewerId).map { it.catalogStyle.category() }.toSet()
}
