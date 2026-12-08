package no.bryggerkonkurranse.model

import java.util.UUID

data class CompetitionOrganizers(
    val candidates: List<CompetitionOrganizer>,
    val selectedIds: List<UUID>,
)
