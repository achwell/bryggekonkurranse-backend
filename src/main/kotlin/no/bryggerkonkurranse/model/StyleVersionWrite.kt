package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class StyleVersionWrite(
    @field:NotBlank @field:Size(max = 80) val label: String,
    val categories: List<@Valid StyleCategoryData>,
)
