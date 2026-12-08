package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

data class JudgingSiteWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    val judgeIds: List<UUID>,
)
