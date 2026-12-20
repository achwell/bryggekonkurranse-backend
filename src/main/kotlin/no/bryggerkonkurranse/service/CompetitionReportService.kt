package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.PublishedResultsMapper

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
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val publications: CompetitionResultRepository,
    private val publishedResultsMapper: PublishedResultsMapper,
    private val reportPdf: CompetitionReportPdf,
    private val reportCsv: CompetitionReportCsv,
) {
    fun report(
        competitionId: UUID,
        actorId: UUID,
    ): CompetitionReportData {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId, lock = false)
        val publication = publications.findWithRowsByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val rows = publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        val results = publishedResultsMapper.toModel(publication = publication, brewerId = null, sharedCategories = emptySet())
        val reviews =
            rows.associate { row ->
                row.entryId.toString() to
                    row.reviews.mapIndexed { index, (val score, val feedback, val roundName) ->
                        CompetitionReportReview(
                            round = roundName ?: backendText("backendReportReviewFallback", "number" to "${index + 1}"),
                            score = score,
                            feedback = feedback.orEmpty(),
                        )
                    }
            }
        return CompetitionReportData(name = competition.name, results = results, reviews = reviews)
    }

    fun downloadPdf(
        competitionId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray =
        report(competitionId = competitionId, actorId = actorId).let { (val name, val results, val reviews) ->
            reportPdf.render(name = name, results = results, reviews = reviews, locale = locale)
        }

    fun downloadCsv(
        competitionId: UUID,
        actorId: UUID,
    ): ByteArray = reportCsv.render(report = report(competitionId = competitionId, actorId = actorId))
}
