package no.bryggerkonkurranse.model

import java.time.LocalDate

data class JudgeReview(
    val score: Int,
    val feedback: String?,
    val sheet: CompletedJudgeSheet?,
    val date: LocalDate?,
)
