package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class DisqualificationWrite(
    @field:NotBlank @field:Size(max = 8000) val comment: String,
)
