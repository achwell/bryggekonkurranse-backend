package no.bryggerkonkurranse.model

import java.util.UUID

data class OrganizationMembershipWrite(
    val userId: UUID,
    val roles: Set<OrganizationRole>,
    val member: Boolean = true,
)
