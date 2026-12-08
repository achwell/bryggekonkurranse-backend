package no.bryggerkonkurranse.model

import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class JudgeCriterion(
    @field:NotNull @field:Min(0) @field:Digits(integer = 2, fraction = 0) val score: Double?,
    @field:NotBlank @field:Size(max = 8000) val description: String,
    @field:Size(max = 8000) val deduction: String? = null,
)
