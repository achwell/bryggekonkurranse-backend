package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.JudgeCriterion
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

internal object JudgeSheetScoring {
    fun criterionScore(
        criterion: JudgeCriterion,
        maximum: Int,
        labelKey: String,
        requiresDeduction: Boolean = true,
    ): Int {
        val label = backendText(labelKey).lowercase(java.util.Locale.ROOT)
        val score =
            criterion.score?.let(::wholeScore)
                ?: throw invalidSheet(backendText("backendCriterionScoreRequired", "criterion" to label))
        if (score !in 0..maximum) {
            throw invalidSheet(backendText("backendCriterionScoreRange", "maximum" to maximum.toString(), "criterion" to label))
        }
        if (requiresDeduction && score < maximum && criterion.deduction.isNullOrBlank()) {
            throw invalidSheet(backendText("backendCriterionDeduction", "criterion" to label))
        }
        return score
    }

    fun wholeScore(score: Double): Int? = score.toInt().takeIf { it in 0..50 && it.toDouble() == score }

    fun invalidSheet(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)
}
