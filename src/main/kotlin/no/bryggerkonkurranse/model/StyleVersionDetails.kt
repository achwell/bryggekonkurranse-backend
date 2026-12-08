package no.bryggerkonkurranse.model

import java.util.UUID

data class StyleVersionDetails(
    val id: UUID,
    val label: String,
    val categories: List<StyleCategoryData>,
)
