package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.Size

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
