package no.bryggerkonkurranse.model

import java.util.UUID

data class StyleGuidelineDetails(
    val id: UUID,
    val name: String,
    val beverageType: BeverageType,
    val versions: List<StyleVersionSummary>,
    val isDefault: Boolean,
)
