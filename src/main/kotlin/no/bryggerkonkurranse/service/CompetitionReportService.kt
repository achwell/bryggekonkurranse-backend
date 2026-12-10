package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.Locale
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionReportService(
    private val competitionService: CompetitionService,
    private val publications: CompetitionResultRepository,
    private val publishedResultsMapper: PublishedResultsMapper,
    private val reportPdf: CompetitionReportPdf,
    private val reportCsv: CompetitionReportCsv,
) {
    fun report(
        competitionId: UUID,
        actorId: UUID,
    ): CompetitionReportData {
        val competition = competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val rows = publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        val results = publishedResultsMapper.toModel(publication, null, emptySet())
        val reviews =
            rows.associate { row ->
                row.entryId.toString() to
                    row.reviews.mapIndexed { index, review ->
                        CompetitionReportReview(
                            review.roundName ?: backendText("backendReportReviewFallback", "number" to "${index + 1}"),
                            review.score,
                            review.feedback.orEmpty(),
                        )
                    }
            }
        return CompetitionReportData(competition.name, results, reviews)
    }

    fun downloadPdf(
        competitionId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray = report(competitionId, actorId).let { reportPdf.render(it.name, it.results, it.reviews, locale) }

    fun downloadCsv(
        competitionId: UUID,
        actorId: UUID,
    ): ByteArray = reportCsv.render(report(competitionId, actorId))
}
