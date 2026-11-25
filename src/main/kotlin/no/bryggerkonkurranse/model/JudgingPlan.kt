package no.bryggerkonkurranse.model

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.util.UUID

enum class JudgingStage {
    PRELIMINARY,
    CATEGORY_FINAL,
    OVERALL_FINAL,
}

data class JudgingSite(
    val id: UUID,
    val versionId: UUID,
    val categoryNumber: Int,
    val name: String,
    val judgeIds: List<UUID>,
)

data class JudgingRound(
    val id: UUID,
    val siteId: UUID,
    val stage: JudgingStage,
    val name: String,
    val closed: Boolean,
    val entryIds: List<UUID>,
    val ineligibleJudgeIds: List<UUID> = emptyList(),
)

data class JudgingSiteWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    val judgeIds: List<UUID?>,
)

data class JudgingRoundWrite(
    val siteId: UUID,
    val stage: JudgingStage,
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:NotEmpty val entryIds: List<UUID?>,
)

data class JudgingRoundInfo(
    val id: UUID,
    val name: String,
    val siteName: String,
    val stage: JudgingStage,
    val closed: Boolean,
)
