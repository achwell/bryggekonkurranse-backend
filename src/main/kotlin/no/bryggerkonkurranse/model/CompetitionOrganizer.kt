package no.bryggerkonkurranse.model

import java.util.UUID

data class CompetitionOrganizer(
    val id: UUID,
    val name: String,
    val active: Boolean,
)
