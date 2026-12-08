package no.bryggerkonkurranse.model

import java.util.UUID

data class JudgingJudge(
    val id: UUID,
    val name: String,
    val judgeNumber: Int? = null,
)
