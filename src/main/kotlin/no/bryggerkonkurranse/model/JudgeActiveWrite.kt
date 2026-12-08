package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

data class JudgeActiveWrite(
    @field:Schema(description = "Whether this judge can be selected for new judging assignments")
    val active: Boolean,
)
