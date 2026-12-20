package no.bryggerkonkurranse.resource

import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.OrganizationMembershipWrite
import no.bryggerkonkurranse.service.OrganizationMembershipAdminService
import org.springframework.security.core.Authentication
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping(ADMIN_USERS_API_PATH, version = AUTH_VERSION)
class OrganizationMembershipResource(
    private val organizationMemberships: OrganizationMembershipAdminService,
) {
    @GetMapping("/organizations/{organizationId}/memberships")
    @Transactional(readOnly = true)
    fun memberships(
        @PathVariable organizationId: UUID,
        authentication: Authentication,
    ): List<OrganizationMembershipWrite> =
        organizationMemberships.memberships(organizationId, (authentication.principal as SessionUser).userId)

    @PutMapping("/organizations/{organizationId}/memberships")
    @Transactional
    fun setMembership(
        @PathVariable organizationId: UUID,
        @RequestBody body: OrganizationMembershipWrite,
        authentication: Authentication,
    ) = organizationMemberships.setMembership(organizationId, body, (authentication.principal as SessionUser).userId)
}
