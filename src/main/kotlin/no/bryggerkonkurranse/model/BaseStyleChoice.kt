package no.bryggerkonkurranse.model

import java.util.UUID

data class BaseStyleChoice(
    val id: UUID,
    val categoryNumber: Int,
    val code: String,
    val name: String,
    val versionLabel: String,
)
