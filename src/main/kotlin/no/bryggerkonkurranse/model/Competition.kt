package no.bryggerkonkurranse.model

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.util.UUID

data class CompetitionWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    val eventDate: LocalDate? = null,
    @field:Size(max = 8000) val description: String? = null,
    val styleVersionIds: List<UUID?>? = null,
    val judgingStages: List<JudgingStage?>? = null,
    @field:Min(1) val preliminaryAdvances: Int? = null,
    @field:Min(1) val categoryFinalAdvances: Int? = null,
    val registrationDeadline: LocalDate? = null,
    val shareCategoryReviews: Boolean? = null,
    val styleCategorySelections: List<CompetitionCategorySelection?>? = null,
    val showJudgeNames: Boolean? = null,
)

data class CompetitionCategorySelection(val versionId: UUID, val categoryNumbers: List<Int?>)

data class CompetitionDetails(
    val id: UUID,
    val organizerId: UUID?,
    val name: String,
    val eventDate: LocalDate?,
    val description: String?,
    val styleVersions: List<CompetitionStyleVersion>,
    val coOrganizerIds: List<UUID>,
    val judgingStages: List<JudgingStage>,
    val preliminaryAdvances: Int,
    val categoryFinalAdvances: Int,
    val registrationDeadline: LocalDate?,
    val shareCategoryReviews: Boolean,
    val showJudgeNames: Boolean,
)

data class CompetitionOrganizer(val id: UUID, val name: String, val active: Boolean)

data class CompetitionOrganizers(
    val candidates: List<CompetitionOrganizer>,
    val selectedIds: List<UUID>,
)

data class CompetitionOrganizersWrite(val organizerIds: List<UUID>)

data class CompetitionStyleVersion(
    val guidelineId: UUID,
    val guidelineName: String,
    val versionId: UUID,
    val versionLabel: String,
    val categoryNumbers: List<Int>? = null,
)
