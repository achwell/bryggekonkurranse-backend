package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class OrganizationWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:Pattern(regexp = "^[0-9]{9}$") val organizationNumber: String,
    @field:Pattern(regexp = "^data:image/(png|jpeg);base64,[A-Za-z0-9+/]+={0,2}$")
    @field:Size(max = 2800000) val logoDataUrl: String? = null,
)
