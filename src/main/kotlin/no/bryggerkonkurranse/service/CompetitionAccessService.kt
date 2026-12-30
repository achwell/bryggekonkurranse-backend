package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

internal data class VisibleCompetitionContext(
    val competition: Competition,
    val actor: User,
)

@Service
class CompetitionAccessService(
    private val competitions: CompetitionRepository,
    private val users: UserRepository,
    private val organizations: OrganizationRepository,
) {
    internal fun visibleCompetition(
        id: UUID,
        actorId: UUID,
    ): VisibleCompetitionContext {
        val actor = users.findWithRolesAndOrganizationsById(actorId) ?: unauthorized()
        val competition = competitions.findDetailsById(id) ?: notFound()
        requireVisible(actor, competition)
        return VisibleCompetitionContext(competition, actor)
    }

    internal fun requireVisible(
        actor: User,
        competition: Competition,
    ) {
        if (competition.organization?.locked == true) notFound()
        if (!actor.isMaster() &&
            DemoTenantBoundary.isDemoFixtureUser(actor) != DemoTenantBoundary.isDemoOrganization(competition.organization?.id)
        ) {
            notFound()
        }
        if (!actor.isMaster() && !competition.openToAllBrewers &&
            actor.organizations.none {
                !it.organization.locked && it.organization.id == competition.organization?.id
            }
        ) {
            notFound()
        }
    }

    fun manageableCompetition(
        id: UUID,
        actorId: UUID,
        lock: Boolean = true,
    ): Competition {
        val actor =
            (if (lock) users.lockWithRolesAndOrganizationsById(actorId) else users.findWithRolesAndOrganizationsById(actorId))
                ?: unauthorized()
        val competition = (if (lock) competitions.lockByIdWithOrganization(id) else competitions.findWithOrganization(id)) ?: notFound()
        if (!actor.isMaster() && competition.organization?.locked == true) notFound()
        if (!actor.isMaster() &&
            DemoTenantBoundary.isDemoFixtureUser(actor) != DemoTenantBoundary.isDemoOrganization(competition.organization?.id)
        ) {
            notFound()
        }
        if (!actor.isMaster() &&
            actor.organizations.none {
                it.organization.id == competition.organization?.id && it.role in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER)
            } && competition.coOrganizers.none { it.id == actorId }
        ) {
            forbidden()
        }
        return competition
    }

    fun organization(
        actorId: UUID,
        requestedId: UUID?,
    ): Organization {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (actor.isMaster()) {
            return requestedId?.let { organizations.findById(it).orElse(null)?.takeUnless(Organization::locked) }
                ?: organizations.findAll().filterNot { it.locked }.minByOrNull { it.name }
                ?: notFound()
        }
        val actorIsDemoFixture = DemoTenantBoundary.isDemoFixtureUser(actor)
        val membership =
            actor.organizations.firstOrNull {
                DemoTenantBoundary.isDemoOrganization(it.organization.id) == actorIsDemoFixture &&
                    (requestedId == null || it.organization.id == requestedId)
            }
        if (membership == null || membership.organization.locked ||
            membership.role !in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER)
        ) {
            forbidden()
        }
        return membership.organization
    }

    private fun unauthorized(): Nothing = throw ResponseStatusException(HttpStatus.UNAUTHORIZED)

    private fun forbidden(): Nothing = throw ResponseStatusException(HttpStatus.FORBIDDEN)

    private fun notFound(): Nothing = throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
