package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.LocalDate

@Schema(enumAsRef = true)
enum class JudgeQualification { NORBRYGG, BJCP, SHBF, OTHER, NOT_CERTIFIED }

@Schema(enumAsRef = true)
enum class SampleContainer { GLASS_BOTTLE, PET_BOTTLE, CAN }

@Schema(enumAsRef = true)
enum class SampleFill { LOW, NORMAL, HIGH, TO_TOP }

@Schema(enumAsRef = true)
enum class SampleColor {
    LIGHT_STRAW, STRAW, GOLD, AMBER, COPPER, DARK_COPPER, RED_BROWN, DARK_BROWN, BROWN_BLACK, BLACK, PINK, RED,
}

@Schema(enumAsRef = true)
enum class SampleClarity { CLEAR, SLIGHT_HAZE, MODERATE_HAZE, HEAVY_HAZE, OPAQUE }

@Schema(enumAsRef = true)
enum class SampleBody { LIGHT, MEDIUM, FULL }

@Schema(enumAsRef = true)
enum class SampleCarbonation { FLAT, LOW, MEDIUM, HIGH, OVERCARBONATED }

data class JudgeCriterion(
    @field:NotNull @field:Min(0) @field:Digits(integer = 2, fraction = 0) val score: BigDecimal?,
    @field:NotBlank @field:Size(max = 8000) val description: String,
    @field:Size(max = 8000) val deduction: String? = null,
)

data class JudgeSheet(
    val qualification: JudgeQualification,
    val container: SampleContainer,
    val fill: SampleFill,
    @field:Size(max = 8000) val containerComment: String? = null,
    @field:Valid val aroma: JudgeCriterion,
    @field:Valid val appearance: JudgeCriterion,
    val color: SampleColor,
    val clarity: SampleClarity,
    val particles: Boolean = false,
    @field:Valid val flavor: JudgeCriterion,
    @field:Valid val mouthfeel: JudgeCriterion,
    val body: SampleBody,
    val carbonation: SampleCarbonation,
)

data class CompletedJudgeSheet(val assessment: JudgeSheet, val date: LocalDate)
