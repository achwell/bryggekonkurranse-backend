package no.bryggerkonkurranse.model

import java.util.UUID

data class RoundResultsPreview(
    val id: UUID,
    val name: String,
    val stage: JudgingStage,
    val closed: Boolean,
    val results: List<RankedBeerResult>,
)
