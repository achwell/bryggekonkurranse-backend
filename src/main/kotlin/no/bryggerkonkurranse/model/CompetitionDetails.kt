package no.bryggerkonkurranse.model

import java.time.LocalDate
import java.util.UUID

data class CompetitionDetails(
    val organizationId: UUID?,
    val openToAllBrewers: Boolean,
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
    val status: CompetitionStatus,
    val hasEntries: Boolean,
    val hasJudgingBeenDone: Boolean,
    val readyForJudging: Boolean,
)
