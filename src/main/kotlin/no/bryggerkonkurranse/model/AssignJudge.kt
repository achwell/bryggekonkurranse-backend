package no.bryggerkonkurranse.model

import java.util.UUID

data class AssignJudge(
    val entryId: UUID,
    val judgeId: UUID,
    val roundId: UUID,
)
