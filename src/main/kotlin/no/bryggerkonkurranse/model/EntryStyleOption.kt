package no.bryggerkonkurranse.model

import java.util.UUID

data class EntryStyleOption(
    val styleId: UUID,
    val versionId: UUID,
    val guidelineName: String,
    val versionLabel: String,
    val categoryNumber: Int,
    val categoryName: String,
    val code: String,
    val name: String,
    val beverageType: BeverageType,
    val abvMin: Double?,
    val abvMax: Double?,
    val ibuMin: Double?,
    val ibuMax: Double?,
    val ebcMin: Double?,
    val ebcMax: Double?,
)
