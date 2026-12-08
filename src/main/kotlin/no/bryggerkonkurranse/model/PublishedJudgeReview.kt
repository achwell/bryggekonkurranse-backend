package no.bryggerkonkurranse.model

import java.time.LocalDate

data class PublishedJudgeReview(
    val score: Int,
    val feedback: String?,
    val roundName: String?,
    val sheet: CompletedJudgeSheet?,
    val date: LocalDate?,
    val judgeLabel: String,
)
