package no.bryggerkonkurranse.model

import java.util.UUID

data class JudgingRound(
    val id: UUID,
    val siteId: UUID,
    val stage: JudgingStage,
    val name: String,
    val closed: Boolean,
    val entryIds: List<UUID>,
    val ineligibleJudgeIds: List<UUID> = emptyList(),
    // Null identifies flights created before panel assignment was required.
    val panelJudgeIds: List<UUID> = emptyList(),
    val panelManaged: Boolean = false,
    val panelId: UUID? = null,
)
