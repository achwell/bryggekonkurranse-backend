package no.bryggerkonkurranse.model

import java.util.UUID

data class CompetitionOrganizersWrite(
    val organizerIds: List<UUID>,
)
