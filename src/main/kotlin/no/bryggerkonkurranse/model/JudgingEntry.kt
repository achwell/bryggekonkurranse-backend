package no.bryggerkonkurranse.model

import java.util.UUID

data class JudgingEntry(
    val id: UUID,
    val name: String,
    val style: BeerEntryStyle,
    val assignments: List<OrganizerAssignment>,
    val ineligibleJudgeIds: List<UUID>,
    val disqualificationComment: String?,
)
