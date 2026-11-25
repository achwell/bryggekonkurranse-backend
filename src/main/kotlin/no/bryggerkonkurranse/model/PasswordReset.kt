package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class PasswordResetRequest(
    @field:NotBlank @field:Email @field:Size(max = 254) val email: String,
)

data class PasswordResetConfirmation(
    @field:Pattern(regexp = "^[A-Za-z0-9_-]{43}$")
    @field:Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    val token: String,

    @field:NotBlank @field:Size(min = 12, max = 128)
    @field:Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
    val password: String,
)
