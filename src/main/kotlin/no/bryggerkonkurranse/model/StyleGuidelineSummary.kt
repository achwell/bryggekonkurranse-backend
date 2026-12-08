package no.bryggerkonkurranse.model

import java.util.UUID

data class StyleGuidelineSummary(
    val id: UUID,
    val name: String,
    val beverageType: BeverageType,
    val isDefault: Boolean,
)
