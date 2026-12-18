package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.PublishedCompetitionResults

data class CompetitionReportData(
    val name: String,
    val results: PublishedCompetitionResults,
    val reviews: Map<String, List<CompetitionReportReview>>,
)

data class CompetitionReportReview(
    val round: String,
    val score: Int,
    val feedback: String,
)
