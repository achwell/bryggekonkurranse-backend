package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.PublishedReview

fun formatJudgeNumber(number: Int): String = number.toString().padStart(3, '0')

fun PublishedReview.judgeLabel(
    showJudgeNames: Boolean,
    fallbackNumber: Int,
    anonymous: (String) -> String,
): String = judgeName?.takeIf { showJudgeNames && it.isNotBlank() } ?: anonymous(formatJudgeNumber(judgeNumber ?: fallbackNumber))
