package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.CompetitionResultRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.Locale
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionJudgeSheetDownloadService(
    private val competitionAccess: CompetitionAccessService,
    private val publications: CompetitionResultRepository,
    private val judgeSheetPdf: JudgeSheetPdf,
) {
    fun downloadCompetitionJudgeSheets(
        competitionId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId, lock = false)
        val publication = publications.findWithRowsByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val groups =
            publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId })).mapNotNull { row ->
                val reviews = row.reviews.filter { it.sheet != null }
                if (reviews.isEmpty()) {
                    null
                } else {
                    JudgeSheetGroup(
                        entryId = row.entryId,
                        style = row.style,
                        reviews = reviews,
                        showJudgeNames = competition.showJudgeNames,
                    )
                }
            }
        if (groups.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(competition = competition.name, groups = groups, locale = locale)
    }
}
