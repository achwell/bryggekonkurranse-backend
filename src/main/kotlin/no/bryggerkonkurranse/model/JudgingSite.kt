package no.bryggerkonkurranse.model

import java.util.UUID

data class JudgingSite(
    val id: UUID,
    val versionId: UUID,
    val categoryNumber: Int,
    val name: String,
    val judgeIds: List<UUID>,
)
