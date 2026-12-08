package no.bryggerkonkurranse.model

data class StyleImportConflict(
    val key: String,
    val categoryNumber: Int,
    val styleCode: String,
    val styleName: String,
    val field: String,
    val source: String?,
    val local: String?,
    val incoming: String?,
)
