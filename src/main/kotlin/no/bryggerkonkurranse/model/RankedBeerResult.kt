package no.bryggerkonkurranse.model

import java.util.UUID

data class RankedBeerResult(
    val entryId: UUID,
    val rank: Int,
    val name: String,
    val style: BeerEntryStyle,
    val averageScore: Double,
    val reviewCount: Int,
    val judgingStage: JudgingStage?,
    val breweryName: String?,
)
