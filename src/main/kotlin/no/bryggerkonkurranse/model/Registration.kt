package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.media.Schema.AccessMode
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class Registration(
    @field:NotBlank
    @field:Size(min = 12, max = 128)
    @field:Schema(format = "password", accessMode = AccessMode.WRITE_ONLY)
    val password: String,

    @field:Valid
    @field:NotNull
    val profile: ProfileFields,
)
