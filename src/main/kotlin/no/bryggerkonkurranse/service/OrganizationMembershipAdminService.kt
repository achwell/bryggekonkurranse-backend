package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.model.OrganizationMembershipWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class OrganizationMembershipAdminService(
    private val users: UserRepository,
    private val organizations: OrganizationRepository,
) {
    fun memberships(
        organizationId: UUID,
        actorId: UUID,
    ): List<OrganizationMembershipWrite> {
        requireOrganizationAdmin(organizationId, actorId)
        return users.findAll().flatMap { user ->
            user.organizations
                .filter { it.organization.id == organizationId }
                .groupBy { it.user.id }
                .map { [userId, memberships] ->
                    OrganizationMembershipWrite(checkNotNull(userId), memberships.mapNotNull { it.role }.toSet())
                }
        }
    }

    @Transactional
    fun setMembership(
        organizationId: UUID,
        body: OrganizationMembershipWrite,
        actorId: UUID,
    ) {
        requireOrganizationAdmin(organizationId, actorId)
        val organization = organizations.findById(organizationId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        val user = users.lockById(body.userId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        user.organizations.removeIf { it.organization.id == organizationId }
        if (body.member) {
            if (body.roles.isEmpty()) {
                user.organizations.add(OrganizationMembership(organization = organization, user = user, role = null))
            } else {
                body.roles.forEach { role ->
                    user.organizations.add(OrganizationMembership(organization = organization, user = user, role = role))
                }
            }
        }
    }

    private fun requireOrganizationAdmin(
        organizationId: UUID,
        actorId: UUID,
    ) {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        val organization = organizations.findById(organizationId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        if (!actor.isMaster() &&
            (organization.locked || actor.organizations.none { it.organization.id == organizationId && it.role == OrganizationRole.ADMIN })
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
    }
}
