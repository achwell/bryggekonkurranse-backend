package no.bryggerkonkurranse.model

data class StyleImportResolution(
    val revision: String,
    val choices: Map<String, StyleImportChoice>,
)
