package no.bryggerkonkurranse.model

import java.time.LocalDate

data class CompletedJudgeSheet(
    val assessment: JudgeSheet,
    val date: LocalDate,
)
