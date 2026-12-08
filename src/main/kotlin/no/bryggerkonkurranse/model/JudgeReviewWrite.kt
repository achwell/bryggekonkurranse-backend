package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class JudgeReviewWrite(
    @field:Min(0) @field:Max(50) @field:Digits(integer = 2, fraction = 0) val score: Double? = null,
    @field:Size(max = 8000) val feedback: String? = null,
    @field:Valid val sheet: JudgeSheet? = null,
    val date: LocalDate? = null,
)
