package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.util.formatJudgeNumber

fun PublishedReview.judgeLabel(
    showJudgeNames: Boolean,
    fallbackNumber: Int,
    anonymous: (String) -> String,
): String = judgeName?.takeIf { showJudgeNames && it.isNotBlank() } ?: anonymous(formatJudgeNumber(judgeNumber ?: fallbackNumber))
