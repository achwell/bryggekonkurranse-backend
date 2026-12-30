package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

data class OrganizationUserScope(
    val organizationIds: Set<UUID>,
    val allOrganizations: Boolean,
)

@Service
class OrganizationUserAccessService(
    private val users: UserRepository,
) {
    fun scopeFor(actorId: UUID): OrganizationUserScope {
        val actor = users.findWithRolesAndOrganizationsById(actorId) ?: unauthorized()
        if (actor.isMaster()) return OrganizationUserScope(emptySet(), allOrganizations = true)
        val organizationIds =
            actor.organizations
                .filter { it.role == OrganizationRole.ADMIN && !it.organization.locked }
                .mapNotNull { it.organization.id }
                .toSet()
        if (organizationIds.isEmpty()) forbidden()
        if (organizationIds.any { DemoTenantBoundary.isDemoOrganization(it) != DemoTenantBoundary.isDemoFixtureUser(actor) }) forbidden()
        return OrganizationUserScope(organizationIds, allOrganizations = false)
    }

    fun requireCanAdminister(
        actorId: UUID,
        organizationId: UUID,
    ) {
        val scope = scopeFor(actorId)
        if (!scope.allOrganizations && organizationId !in scope.organizationIds) forbidden()
    }

    fun requireManagedUser(
        actorId: UUID,
        target: User,
    ) {
        val scope = scopeFor(actorId)
        if (scope.allOrganizations) return
        if (target.isMaster() ||
            DemoTenantBoundary.isDemoFixtureUser(target) != scope.organizationIds.all(DemoTenantBoundary::isDemoOrganization) ||
            target.organizations.isEmpty() ||
            target.organizations.any { it.organization.locked || it.organization.id !in scope.organizationIds }
        ) {
            forbidden()
        }
    }

    private fun unauthorized(): Nothing = throw ResponseStatusException(HttpStatus.UNAUTHORIZED)

    private fun forbidden(): Nothing = throw ResponseStatusException(HttpStatus.FORBIDDEN)
}
