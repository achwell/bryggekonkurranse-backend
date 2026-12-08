package no.bryggerkonkurranse.model

import java.util.UUID

data class JudgingRoundInfo(
    val id: UUID,
    val name: String,
    val siteName: String,
    val stage: JudgingStage,
    val closed: Boolean,
)
