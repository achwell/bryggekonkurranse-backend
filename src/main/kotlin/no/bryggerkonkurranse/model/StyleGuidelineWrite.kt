package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class StyleGuidelineWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    val beverageType: BeverageType? = null,
)
