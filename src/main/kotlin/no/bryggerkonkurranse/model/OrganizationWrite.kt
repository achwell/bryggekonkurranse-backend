package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import jakarta.validation.constraints.Pattern
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull

data class OrganizationWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:Pattern(regexp = "^[0-9]{9}$") val organizationNumber: String,
    @field:Pattern(regexp = "^data:image/(png|jpeg);base64,[A-Za-z0-9+/]+={0,2}$")
    @field:Size(max = 2800000) val logoDataUrl: String? = null,
)

data class OrganizationRegistration(
    @field:Valid @field:NotNull val account: Registration,
    @field:Valid @field:NotNull val organization: OrganizationWrite,
)

data class OrganizationView(val id: java.util.UUID, val name: String, val organizationNumber: String, val logoDataUrl: String?, val locked: Boolean)

data class LockedWrite(val locked: Boolean)
