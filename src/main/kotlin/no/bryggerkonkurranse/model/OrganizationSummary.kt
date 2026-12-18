package no.bryggerkonkurranse.model

import java.util.UUID

data class OrganizationSummary(
    val id: UUID,
    val name: String,
    val roles: List<OrganizationRole>,
    val organizationNumber: String,
    val logoDataUrl: String?,
)
