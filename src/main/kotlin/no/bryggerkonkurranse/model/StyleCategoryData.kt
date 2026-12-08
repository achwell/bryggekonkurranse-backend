package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size

data class StyleCategoryData(
    @field:Positive val number: Int,
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:Valid val styles: List<BeerStyleData>,
)
