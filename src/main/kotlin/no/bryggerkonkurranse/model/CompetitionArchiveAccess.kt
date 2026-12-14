package no.bryggerkonkurranse.model

import java.util.UUID

data class CompetitionArchiveAccess(
    val competitionId: UUID,
    val canAccess: Boolean,
)
