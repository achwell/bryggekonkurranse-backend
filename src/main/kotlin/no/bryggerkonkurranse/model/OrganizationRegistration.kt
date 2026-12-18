package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull

data class OrganizationRegistration(
    @field:Valid @field:NotNull var account: Registration,
    @field:Valid @field:NotNull var organization: OrganizationWrite,
)
