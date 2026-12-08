package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.util.UUID

data class JudgingRoundWrite(
    val siteId: UUID,
    val stage: JudgingStage,
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:NotEmpty val entryIds: List<UUID>,
)
