package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.CompetitionArchiveAccess
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionArchiveAccessService(
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
    private val users: UserRepository,
    private val assignments: JudgingAssignmentRepository,
) {
    fun archiveAccess(
        actorId: UUID,
        organizationId: UUID?,
    ): List<CompetitionArchiveAccess> {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        val demoActor = DemoTenantBoundary.isDemoFixtureUser(actor)
        if (organizationId != null && !actor.isMaster() && DemoTenantBoundary.isDemoOrganization(organizationId) != demoActor) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        if (organizationId != null && !actor.isMaster() && actor.organizations.none { it.organization.id == organizationId }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val archived =
            competitions.findVisibleArchivedForAccess(
                CompetitionStatus.ARCHIVED,
                actor.isMaster(),
                organizationId,
                demoActor,
                DemoTenantBoundary.demoOrganizationId,
            )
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
}
