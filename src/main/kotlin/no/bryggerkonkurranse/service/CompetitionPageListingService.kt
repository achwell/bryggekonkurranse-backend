package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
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
class CompetitionPageListingService(
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
    private val users: UserRepository,
    private val judgingProgress: JudgingProgressRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
) {
    fun listPage(
        actorId: UUID,
        organizationId: UUID?,
        query: ListPageQuery,
        archived: Boolean?,
    ): PagedList<CompetitionDetails> {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        val demoActor = DemoTenantBoundary.isDemoFixtureUser(actor)
        val memberships = actor.organizations.toSet()
        if (organizationId != null && !actor.isMaster() && DemoTenantBoundary.isDemoOrganization(organizationId) != demoActor) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        if (organizationId != null && !actor.isMaster() && memberships.none { it.organization.id == organizationId }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val organizationIds = memberships.mapNotNull { it.organization.id }.toSet().ifEmpty { setOf(UUID(0, 0)) }
        val adminOrganizationIds =
            memberships
                .filter { it.role == OrganizationRole.ADMIN }
                .mapNotNull { it.organization.id }
                .toSet()
                .ifEmpty { setOf(UUID(0, 0)) }
        val fields = mapOf("name" to "name", "date" to "eventDate")
        val pageable =
            query.pageable(fields, "name").let { pageable ->
                PageRequest.of(pageable.pageNumber, pageable.pageSize, pageable.sort.and(Sort.by("id")))
            }
        val page =
            competitions.findVisiblePageIds(
                master = actor.isMaster(),
                organizationIds = organizationIds,
                adminOrganizationIds = adminOrganizationIds,
                organizationId = organizationId,
                demoActor = demoActor,
                demoOrganizationId = DemoTenantBoundary.demoOrganizationId,
                actorId = actorId,
                search = query.search.trim(),
                archived = archived,
                pageable = pageable,
            )
        val ids = page.content.toList()
        val details = competitions.findDetailsByIds(ids).associateBy { checkNotNull(it.id) }
        val defaultId = guidelineSettings.defaultGuidelineId()
        val hasEntries = entries.findCompetitionIdsWithEntries(ids.toSet())
        val hasJudging = judgingProgress.competitionsWithJudgingDone(ids.toSet())
        val readyForJudging = judgingProgress.competitionsReadyForJudging(ids.toSet())
        return PagedList(
            items =
                ids.mapNotNull(details::get).map { competition ->
                    val id = checkNotNull(competition.id)
                    competition.toDetails(defaultId, id in hasEntries, id in hasJudging, id in readyForJudging)
                },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }
}
