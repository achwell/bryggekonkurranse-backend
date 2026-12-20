package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.EntryFieldOptions
import no.bryggerkonkurranse.model.EntryStyleOption
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class BeerEntryQueryService(
    private val entries: BeerEntryRepository,
    private val competitions: CompetitionRepository,
    private val users: UserRepository,
    private val entryStyles: BeerEntryStyleService,
) {
    fun list(
        competitionId: UUID,
        brewerId: UUID,
    ): List<BeerEntryDetails> {
        requireBrewer(users.findById(brewerId).orElse(null))
        if (!competitions.existsById(competitionId)) throw notFound()
        return entries
            .findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(competitionId, brewerId)
            .map { it.toDetails() }
    }

    fun listPage(
        competitionId: UUID,
        brewerId: UUID,
        query: ListPageQuery,
    ): PagedList<BeerEntryDetails> {
        requireBrewer(users.findById(brewerId).orElse(null))
        if (!competitions.existsById(competitionId)) throw notFound()
        val fields = mapOf("name" to "name", "style" to "catalogStyle.name")
        val requestedPageable = query.pageable(fields, "name")
        val page =
            entries.findPageIdsByCompetitionIdAndBrewerId(
                competitionId = competitionId,
                brewerId = brewerId,
                search = query.search.trim(),
                pageable =
                    PageRequest.of(
                        requestedPageable.pageNumber,
                        requestedPageable.pageSize,
                        requestedPageable.sort.and(Sort.by("id")),
                    ),
            )
        val byId = entries.findAllWithDetailsByIdIn(page.content).associateBy { checkNotNull(it.id) }
        return PagedList(
            items = page.content.mapNotNull(byId::get).map { it.toDetails() },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    fun listStyles(
        competitionId: UUID,
        brewerId: UUID,
    ): List<EntryStyleOption> {
        requireBrewer(users.findById(brewerId).orElse(null))
        val competition = competitions.findDetailsById(competitionId) ?: throw notFound()
        return entryStyles.listStyles(competition)
    }

    fun fieldOptions(
        competitionId: UUID,
        brewerId: UUID,
        styleId: UUID,
        entryId: UUID?,
    ): EntryFieldOptions {
        requireBrewer(users.findById(brewerId).orElse(null))
        val competition = competitions.findDetailsById(competitionId) ?: throw notFound()
        val entry = entryId?.let { entries.findOwnEntry(competitionId, brewerId, it) }
        return entryStyles.fieldOptions(competition = competition, styleId = styleId, existingStyle = entry?.catalogStyle)
    }

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
