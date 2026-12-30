package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.PublishedResultsMapper
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class PublishedCompetitionResultsService(
    private val competitionAccess: CompetitionAccessService,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val publishedResultsMapper: PublishedResultsMapper,
    private val closedRoundResultsService: ClosedRoundResultsService,
) {
    fun getPublished(
        competitionId: UUID,
        actorId: UUID,
        includeResults: Boolean = true,
    ): PublishedCompetitionResults {
        val (competition, actor) = competitionAccess.visibleCompetition(id = competitionId, actorId = actorId)
        val publication = publications.findWithRowsByCompetitionId(competitionId)
        val isBrewer = actor.isMaster() || Role.BREWER in actor.roles
        val brewerId = actorId.takeIf { isBrewer }
        val categories = brewerId?.let { brewer -> entrantCategories(competitionId = competitionId, brewerId = brewer) }.orEmpty()
        val sharedCategories = categories.takeIf { competition.shareCategoryReviews }.orEmpty()
        val published =
            publication?.let {
                publishedResultsMapper
                    .toModel(publication = it, brewerId = brewerId, sharedCategories = sharedCategories, includeResults = includeResults)
            }
                ?: PublishedCompetitionResults(publishedAt = null, results = emptyList(), unscoredEntries = 0)
        if (brewerId == null || categories.isEmpty()) return published
        val withClosedRounds =
            published.copy(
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
        return withClosedRounds
    }

    private fun entrantCategories(
        competitionId: UUID,
        brewerId: UUID,
    ): Set<JudgingCategory> =
        entries
            .findUsedCategoriesByCompetitionAndBrewer(competitionId = competitionId, brewerId = brewerId)
            .map { (val versionId, val categoryNumber) -> JudgingCategory(versionId = versionId, number = categoryNumber) }
            .toSet()
}
