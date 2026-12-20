package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toDetails

import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionArchiveAccess
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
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
class CompetitionListingService(
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
    private val users: UserRepository,
    private val judgingProgress: JudgingProgressRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val access: CompetitionAccessService,
    private val assignments: JudgingAssignmentRepository,
) {
    fun get(id: UUID, actorId: UUID): CompetitionDetails {
        val competition = access.visibleCompetition(id, actorId).competition
        return competition.toDetails(
            guidelineSettings.defaultGuidelineId(),
            entries.existsByCompetitionId(id),
            judgingProgress.hasJudgingBeenDone(id),
        )
    }

    private fun user(id: UUID) = users.findById(id).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }

    fun judgeAssignmentCompetitionIds(actorId: UUID): Set<UUID> {
        user(actorId)
        return assignments.findAssignedCompetitionIds(actorId)
    }

    fun archiveAccess(
        actorId: UUID,
        organizationId: UUID?,
    ): List<CompetitionArchiveAccess> {
        val actor = user(actorId)
        if (organizationId != null && !actor.isMaster() &&
            actor.organizations.none { it.organization.id == organizationId }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val archived =
            competitions.findAllByOrderByNameAsc().filter {
                it.status == CompetitionStatus.ARCHIVED && it.organization?.locked != true &&
                    (actor.isMaster() || it.openToAllBrewers || (organizationId != null && it.organization?.id == organizationId))
            }
        val ids = archived.mapNotNull { it.id }.toSet()
        if (ids.isEmpty()) return emptyList()
        val brewerIds = entries.findCompetitionIdsForBrewer(actorId, ids)
        val judgedIds = assignments.findJudgedCompetitionIds(actorId).intersect(ids)
        val adminOrganizations =
            actor.organizations
                .filter { it.role == OrganizationRole.ADMIN }
                .map { it.organization.id }
                .toSet()
        return archived.map { competition ->
            val id = checkNotNull(competition.id)
            CompetitionArchiveAccess(
                id,
                actor.isMaster() || competition.organization?.id?.let { it in adminOrganizations } == true || id in brewerIds ||
                    id in judgedIds,
            )
        }
    }

    fun list(
        actorId: UUID,
        organizationId: UUID?,
    ): List<CompetitionDetails> {
        val actor = user(actorId)
        if (organizationId != null && !actor.isMaster() &&
            actor.organizations.none { it.organization.id == organizationId }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val defaultId = guidelineSettings.defaultGuidelineId()
        val allCompetitions =
            competitions.findAllByOrderByNameAsc().filter {
                it.organization?.locked != true &&
                    (actor.isMaster() || it.openToAllBrewers || (organizationId != null && it.organization?.id == organizationId))
            }
        if (allCompetitions.isEmpty()) return emptyList()
        val competitionIds = allCompetitions.mapNotNull { it.id }.toSet()
        val competitionIdsWithEntries = entries.findCompetitionIdsWithEntries(competitionIds)
        val competitionIdsWithJudgingDone = judgingProgress.competitionsWithJudgingDone(competitionIds)
        val brewerIds = entries.findCompetitionIdsForBrewer(actorId, competitionIds)
        val judgedIds = assignments.findJudgedCompetitionIds(actorId)
        val adminOrganizations =
            actor.organizations
                .filter { it.role == OrganizationRole.ADMIN }
                .map { it.organization.id }
                .toSet()
        return allCompetitions
            .filter { competition ->
                competition.status != CompetitionStatus.ARCHIVED || actor.isMaster() ||
                    competition.organization?.id?.let { it in adminOrganizations } == true ||
                    competition.id in brewerIds || competition.id in judgedIds
            }.map { competition ->
                val competitionId = checkNotNull(competition.id)
                competition.toDetails(
                    defaultId,
                    competitionId in competitionIdsWithEntries,
                    competitionId in competitionIdsWithJudgingDone,
                )
            }
    }

    fun listPage(
        actorId: UUID,
        organizationId: UUID?,
        query: ListPageQuery,
        archived: Boolean?,
    ): PagedList<CompetitionDetails> {
        val actor = user(actorId)
        val memberships = actor.organizations.toSet()
        if (organizationId != null && !actor.isMaster() && memberships.none { it.organization.id == organizationId }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val organizationIds = memberships.mapNotNull { it.organization.id }.toSet().ifEmpty { setOf(UUID(0, 0)) }
        val adminOrganizationIds = memberships.filter { it.role == OrganizationRole.ADMIN }.mapNotNull { it.organization.id }.toSet().ifEmpty { setOf(UUID(0, 0)) }
        val fields = mapOf("name" to "name", "date" to "eventDate")
        val pageable = query.pageable(fields, "name").let { pageable ->
            PageRequest.of(
                pageable.pageNumber,
                pageable.pageSize,
                pageable.sort.and(Sort.by("id")),
            )
        }
        val page = competitions.findVisiblePageIds(
            master = actor.isMaster(),
            organizationIds = organizationIds,
            adminOrganizationIds = adminOrganizationIds,
            organizationId = organizationId,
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
        return PagedList(
            items = ids.mapNotNull(details::get).map { competition ->
                val id = checkNotNull(competition.id)
                competition.toDetails(defaultId, id in hasEntries, id in hasJudging)
            },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }

}
