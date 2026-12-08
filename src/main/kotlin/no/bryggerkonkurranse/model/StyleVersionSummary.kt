package no.bryggerkonkurranse.model

import java.util.UUID

data class StyleVersionSummary(
    val id: UUID,
    val label: String,
    val isDefault: Boolean,
    val hasOriginalSource: Boolean,
)
