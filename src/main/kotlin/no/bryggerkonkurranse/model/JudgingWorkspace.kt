package no.bryggerkonkurranse.model

data class JudgingWorkspace(
    val judges: List<JudgingJudge>,
    val entries: List<JudgingEntry>,
    val sites: List<JudgingSite>,
    val rounds: List<JudgingRound>,
    val historicalSites: List<JudgingSite>,
    val disqualificationAllowed: Boolean,
    val panels: List<JudgingPanel>,
)
