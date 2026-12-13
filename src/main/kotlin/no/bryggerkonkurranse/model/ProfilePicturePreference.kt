package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotNull

data class ProfilePicturePreference(
    @field:NotNull
    @field:Schema(implementation = ProfilePictureSource::class, requiredMode = Schema.RequiredMode.REQUIRED)
    var source: ProfilePictureSource?,
)
