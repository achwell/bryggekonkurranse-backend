package no.bryggerkonkurranse.model

data class StyleImportPreview(
    val format: String,
    val edition: String,
    val versionLabel: String,
    val categoryCount: Int,
    val styleCount: Int,
    val categories: List<StyleCategoryData>,
    val versionNameInUse: Boolean,
    val previousVersion: StyleVersionSummary?,
    val conflicts: List<StyleImportConflict>,
    val revision: String,
    val previousSourceAvailable: Boolean,
)
