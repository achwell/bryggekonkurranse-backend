package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.PublishedReview

internal fun formatJudgeNumber(number: Int): String = number.toString().padStart(3, '0')

internal fun PublishedReview.judgeLabel(
    showJudgeNames: Boolean,
    fallbackNumber: Int,
    anonymous: (String) -> String,
): String = judgeName?.takeIf { showJudgeNames && it.isNotBlank() } ?: anonymous(formatJudgeNumber(judgeNumber ?: fallbackNumber))
