package no.bryggerkonkurranse.model

import java.util.UUID

data class JudgingPanel(
    val id: UUID,
    val siteId: UUID?,
    val name: String,
    val judgeIds: List<UUID>,
)
