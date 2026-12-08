package no.bryggerkonkurranse.model

import java.util.UUID

data class BeerEntryStyle(
    val styleId: UUID,
    val versionId: UUID,
    val guidelineName: String,
    val versionLabel: String,
    val categoryNumber: Int,
    val categoryName: String,
    val code: String,
    val name: String,
)
