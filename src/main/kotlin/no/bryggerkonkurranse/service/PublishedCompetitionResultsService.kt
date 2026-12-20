package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toModel
import no.bryggerkonkurranse.mapper.PublishedResultsMapper

import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.CompetitionResultRowRepository
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.RankedBeerResult
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class PublishedCompetitionResultsService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val publishedResultsMapper: PublishedResultsMapper,
    private val closedRoundResultsService: ClosedRoundResultsService,
    private val resultRows: CompetitionResultRowRepository,
) {
    fun getPublishedRoundPage(
        competitionId: UUID,
        roundId: UUID,
        actorId: UUID,
        page: Int,
        size: Int,
        search: String,
        sort: String,
        direction: String,
    ): PagedList<RankedBeerResult> {
        competitionAccess.visibleCompetition(id = competitionId, actorId = actorId)
        val result = resultRows.findRoundResultPage(
            competitionId = competitionId,
            roundId = roundId.toString(),
            search = search.trim(),
            sort = sort.takeIf { it in setOf("rank", "name", "score") } ?: "rank",
            descending = direction.equals("desc", ignoreCase = true),
            pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100)),
        )
        if (result.isEmpty) return PagedList(emptyList(), result.number, result.size, result.totalElements, result.totalPages)
        val rows = resultRows.findAllById(result.content.map { UUID.fromString(it.rowId) }).associateBy { checkNotNull(it.id) }
        return PagedList(
            items = result.content.mapNotNull { projection ->
                val id = UUID.fromString(projection.rowId)
                val row = rows[id] ?: return@mapNotNull null
                RankedBeerResult(
                    entryId = row.entryId,
                    rank = projection.ranking.toInt(),
                    name = row.entryName,
                    style = row.style.toModel(),
                    averageScore = projection.averageScore,
                    reviewCount = projection.reviewCount.toInt(),
                    judgingStage = row.judgingStage,
                    breweryName = row.breweryName,
                )
            },
            page = result.number,
            size = result.size,
            totalItems = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    fun getPublishedPage(
        competitionId: UUID,
        actorId: UUID,
        page: Int,
        size: Int,
        search: String,
        sort: String,
        direction: String,
    ): PagedList<RankedBeerResult> {
        competitionAccess.visibleCompetition(id = competitionId, actorId = actorId)
        if (publications.findByCompetitionId(competitionId) == null) {
            return PagedList(emptyList(), page.coerceAtLeast(0), size.coerceIn(1, 100), 0, 0)
        }
        val result = resultRows.findResultIdsPage(
            competitionId = competitionId,
            search = search.trim(),
            sort = sort.takeIf { it in setOf("rank", "name", "score") } ?: "rank",
            descending = direction.equals("desc", ignoreCase = true),
            pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100)),
        )
        if (result.isEmpty) return PagedList(emptyList(), result.number, result.size, result.totalElements, result.totalPages)
        val byId = resultRows.findAllById(result.content).associateBy { checkNotNull(it.id) }
        return PagedList(
            items = result.content.mapNotNull(byId::get).map { row ->
                RankedBeerResult(
                    entryId = row.entryId,
                    rank = row.placing,
                    name = row.entryName,
                    style = row.style.toModel(),
                    averageScore = row.averageScore,
                    reviewCount = row.reviewCount,
                    judgingStage = row.judgingStage,
                    breweryName = row.breweryName,
                )
            },
            page = result.number,
            size = result.size,
            totalItems = result.totalElements,
            totalPages = result.totalPages,
        )
    }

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
            publication?.let { publishedResultsMapper.toModel(publication = it, brewerId = brewerId, sharedCategories = sharedCategories, includeResults = includeResults) }
                ?: PublishedCompetitionResults(publishedAt = null, results = emptyList(), unscoredEntries = 0)
        if (brewerId == null || categories.isEmpty()) return published
        val withClosedRounds = published.copy(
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
