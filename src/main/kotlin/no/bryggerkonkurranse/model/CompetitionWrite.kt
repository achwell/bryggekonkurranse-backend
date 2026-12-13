package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.util.UUID

data class CompetitionWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    val eventDate: LocalDate? = null,
    @field:Size(max = 8000) val description: String? = null,
    @field:Size(max = 100) val styleVersionIds: List<UUID> = emptyList(),
    @field:NotEmpty @field:Size(max = 3) val judgingStages: List<JudgingStage> = JudgingStage.entries,
    @field:Min(1) val preliminaryAdvances: Int? = null,
    @field:Min(1) val categoryFinalAdvances: Int? = null,
    val registrationDeadline: LocalDate? = null,
    val shareCategoryReviews: Boolean? = null,
    @field:ValidElements @field:Size(max = 100) val styleCategorySelections: List<CompetitionCategorySelection> = emptyList(),
    val showJudgeNames: Boolean? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, defaultValue = "PLANNING")
    val status: CompetitionStatus = CompetitionStatus.PLANNING,
    val copyFromCompetitionId: UUID? = null,
    val organizationId: UUID? = null,
    val openToAllBrewers: Boolean = false,
)
