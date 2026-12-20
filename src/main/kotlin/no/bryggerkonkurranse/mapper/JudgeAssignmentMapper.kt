package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.EntryMeasurementsData
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.JudgeReview
import no.bryggerkonkurranse.model.JudgingRoundInfo
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.service.formatJudgeNumber
import no.bryggerkonkurranse.service.submittedFields
import no.bryggerkonkurranse.service.styleCode
import no.bryggerkonkurranse.service.toModel
import org.springframework.stereotype.Component

@Component
class JudgeAssignmentMapper {
    private fun JudgingAssignment.review() =
        score?.let { JudgeReview(score = it, feedback = feedback, sheet = sheet, date = sheet?.date ?: reviewDate) }

    fun judgingProfileStyle(entry: BeerEntry): BeerStyle? = with(entry) {
        if (beverageType != BeverageType.BEER) return null
        val baseField =
            catalogStyle.entryFields.firstOrNull { (val label, val type) ->
                type == StyleEntryFieldType.BASE_STYLE && label.trim().equals("Grunnleggende stil", ignoreCase = true)
            }
        return fieldValues.firstOrNull { it.fieldId == baseField?.id }?.baseStyle ?: catalogStyle
    }

    fun JudgingAssignment.toJudgeAssignment(
        round: JudgingRoundInfo?,
        profileStyle: BeerStyle?,
        qualifications: List<JudgeQualification>,
        judgeNumber: Int?,
    ) = JudgeAssignment(
        id = checkNotNull(id),
        entryId = checkNotNull(entry.id),
        style = entry.style.toModel(),
        review = review(),
        round = round,
        beverageType = entry.beverageType,
        judgeName =
            if (entry.competition.showJudgeNames) {
                judge.displayName
            } else {
                backendText("backendPdfAnonymous", "number" to formatJudgeNumber(checkNotNull(judgeNumber)))
            },
        judgeQualifications = qualifications,
        styleProfile = profileStyle?.profile?.toData(),
        styleProfileSource = profileStyle?.let { "${styleCode(categoryNumber = it.category.number, code = it.code)} ${it.name}" },
        measurements =
            entry.measurements?.let { (val abv, val ibu, val ebc, val brewDate, val productionDate, val sweetness, val carbonation) ->
                EntryMeasurementsData(
                    abv = abv,
                    ibu = ibu,
                    ebc = ebc,
                    brewDate = brewDate,
                    productionDate = productionDate,
                    sweetness = sweetness,
                    carbonation = carbonation,
                )
            },
        customFields = entry.submittedFields(),
        disqualificationComment = entry.disqualificationComment,
    )

}
