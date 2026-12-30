package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toRankedResult
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.repository.CompetitionResultRowRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class PublishedCompetitionRoundResultsPageService(
    private val competitionAccess: CompetitionAccessService,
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
        (val pageable, val search1 = search, val sort1 = sort, val descending) =
            PublishedResultPageQuery
                .create(page, size, search, sort, direction)
        val result =
            resultRows.findRoundResultPage(
                competitionId = competitionId,
                roundId = roundId.toString(),
                search = search1,
                sort = sort1,
                descending = descending,
                pageable = pageable,
            )
        if (result.isEmpty) return PagedList(emptyList(), result.number, result.size, result.totalElements, result.totalPages)
        val rows = resultRows.findAllById(result.content.map { UUID.fromString(it.rowId) }).associateBy { checkNotNull(it.id) }
        return PagedList(
            items =
                result.content.mapNotNull { projection ->
                    val id = UUID.fromString(projection.rowId)
                    val row = rows[id] ?: return@mapNotNull null
                    row.toRankedResult().copy(
                        rank = projection.ranking.toInt(),
                        averageScore = projection.averageScore,
                        reviewCount = projection.reviewCount.toInt(),
                    )
                },
            page = result.number,
            size = result.size,
            totalItems = result.totalElements,
            totalPages = result.totalPages,
        )
    }
}
