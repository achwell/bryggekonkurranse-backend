package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

data class StyleEntryField(
    val id: UUID,
    @field:NotBlank @field:Size(max = 120) val label: String,
    val type: StyleEntryFieldType,
    val required: Boolean,
)
