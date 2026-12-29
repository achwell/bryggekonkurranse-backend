package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toRankedResult
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.CompetitionResultRowRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class PublishedCompetitionResultsPageService(
    private val competitionAccess: CompetitionAccessService,
    private val publications: CompetitionResultRepository,
    private val resultRows: CompetitionResultRowRepository,
) {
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
        val pageIndex = ListPageQuery(page).pageIndex()
        if (publications.findByCompetitionId(competitionId) == null) {
            return PagedList(emptyList(), pageIndex, size.coerceIn(1, 100), 0, 0)
        }
        (val pageable, val search1 = search, val sort1 = sort, val descending) =
            PublishedResultPageQuery
                .create(page, size, search, sort, direction)
        val result =
            resultRows.findResultIdsPage(
                competitionId = competitionId,
                search = search1,
                sort = sort1,
                descending = descending,
                pageable = pageable,
            )
        if (result.isEmpty) return PagedList(emptyList(), result.number, result.size, result.totalElements, result.totalPages)
        val rows = resultRows.findAllById(result.content).associateBy { checkNotNull(it.id) }
        return PagedList(
            items = result.content.mapNotNull(rows::get).map { it.toRankedResult() },
            page = result.number,
            size = result.size,
            totalItems = result.totalElements,
            totalPages = result.totalPages,
        )
    }
}
