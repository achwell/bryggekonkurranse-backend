package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.util.UUID

data class AssignJudge(val entryId: UUID, val judgeId: UUID, val roundId: UUID)

data class JudgeReviewWrite(
    @field:Min(0) @field:Max(50) @field:Digits(integer = 2, fraction = 0) val score: Double? = null,
    @field:Size(max = 8000) val feedback: String? = null,
    @field:Valid val sheet: JudgeSheet? = null,
    val date: LocalDate? = null,
)

data class JudgingWorkspace(
    val judges: List<JudgingJudge>,
    val entries: List<JudgingEntry>,
    val sites: List<JudgingSite>,
    val rounds: List<JudgingRound>,
    val historicalSites: List<JudgingSite>,
    val disqualificationAllowed: Boolean,
    val panels: List<JudgingPanel>,
)

data class JudgingJudge(val id: UUID, val name: String, val judgeNumber: Int? = null)

data class JudgingEntry(
    val id: UUID,
    val name: String,
    val style: BeerEntryStyle,
    val assignments: List<OrganizerAssignment>,
    val ineligibleJudgeIds: List<UUID>,
    val disqualificationComment: String?,
)

data class OrganizerAssignment(
    val id: UUID,
    val judge: JudgingJudge,
    val ineligible: Boolean,
    val review: JudgeReview?,
    val round: JudgingRoundInfo?,
)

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

data class EntryMeasurementsData(
    val abv: Double?,
    val ibu: Double?,
    val ebc: Double?,
    val brewDate: LocalDate?,
    val productionDate: LocalDate?,
    val sweetness: Sweetness?,
    val carbonation: Carbonation?,
)

data class JudgeReview(val score: Int, val feedback: String?, val sheet: CompletedJudgeSheet?, val date: LocalDate?)
