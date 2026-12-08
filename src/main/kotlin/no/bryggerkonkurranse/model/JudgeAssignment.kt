package no.bryggerkonkurranse.model

import java.util.UUID

data class JudgeAssignment(
    val id: UUID,
    val entryId: UUID,
    val style: BeerEntryStyle,
    val review: JudgeReview?,
    val round: JudgingRoundInfo?,
    val beverageType: BeverageType,
    val judgeName: String,
    val judgeQualifications: List<JudgeQualification>,
    val styleProfile: StyleProfileData?,
    val styleProfileSource: String?,
    val measurements: EntryMeasurementsData?,
    val customFields: List<EntryFieldValue>,
    val disqualificationComment: String?,
)
