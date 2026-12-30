package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.JudgeReviewWrite
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class JudgeReviewScoringService {
    fun apply(
        assignment: JudgingAssignment,
        judge: User,
        body: JudgeReviewWrite,
        date: LocalDate,
    ): List<JudgeQualification> {
        val qualifications = judge.effectiveJudgeQualifications()
        val sheet = body.sheet
        if (assignment.entry.beverageType == BeverageType.BEER) {
            if (sheet == null || body.score != null) throw JudgeSheetScoring.invalidSheet(backendText("backendCompleteBeerSheet"))
            if (sheet.qualification !in qualifications) {
                throw JudgeSheetScoring.invalidSheet(backendText("backendSelectProfileQualification"))
            }
            assignment.score = JudgeSheetScoring.criterionScore(criterion = sheet.aroma, maximum = 15, labelKey = "aroma") +
                JudgeSheetScoring.criterionScore(
                    criterion = sheet.appearance,
                    maximum = 5,
                    labelKey = "appearance",
                    requiresDeduction = false,
                ) +
                JudgeSheetScoring.criterionScore(criterion = sheet.flavor, maximum = 25, labelKey = "flavor") +
                JudgeSheetScoring.criterionScore(
                    criterion = sheet.mouthfeel,
                    maximum = 5,
                    labelKey = "mouthfeel",
                    requiresDeduction = false,
                )
            assignment.sheet = CompletedJudgeSheet(assessment = sheet, date = date)
        } else {
            if (sheet != null) throw JudgeSheetScoring.invalidSheet(backendText("backendSheetOnlyForBeer"))
            assignment.score =
                body.score?.let(JudgeSheetScoring::wholeScore) ?: throw JudgeSheetScoring.invalidSheet(backendText("backendEnterScore"))
            assignment.reviewDate = date
        }
        assignment.feedback = body.feedback?.trim()?.takeIf { it.isNotEmpty() }
        return qualifications
    }
}
