package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

data class JudgingPanelWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:Size(min = 2) val judgeIds: List<UUID>,
    val siteId: UUID? = null,
)
