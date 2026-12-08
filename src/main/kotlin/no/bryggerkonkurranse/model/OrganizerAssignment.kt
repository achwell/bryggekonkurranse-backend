package no.bryggerkonkurranse.model

import java.util.UUID

data class OrganizerAssignment(
    val id: UUID,
    val judge: JudgingJudge,
    val ineligible: Boolean,
    val review: JudgeReview?,
    val round: JudgingRoundInfo?,
)
