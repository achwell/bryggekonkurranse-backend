package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.Locale
import java.util.UUID

@Service
@Transactional(readOnly = true)
class JudgeSheetDownloadService(
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val users: UserRepository,
    private val judgeSheetPdf: JudgeSheetPdf,
) {
    fun downloadJudgeSheets(
        competitionId: UUID,
        entryId: UUID,
        actorId: UUID,
        locale: Locale,
        roundId: String? = null,
    ): ByteArray {
        val actor = users.findWithRolesById(actorId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (!actor.isMaster() && Role.BREWER !in actor.roles) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val publication =
            publications.findWithRowsAndCompetitionByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val row =
            publication.rows.firstOrNull { it.entryId == entryId && !it.disqualified }
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!actor.isMaster() && row.brewerId != actorId && (
                !publication.competition.shareCategoryReviews ||
                    row.category() !in entries.entrantCategories(competitionId = competitionId, brewerId = actorId)
            )
        ) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        val reviews = row.reviews.filter { it.sheet != null && (roundId == null || it.publishedRoundId() == roundId) }
        if (reviews.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(
            publication.competition.name,
            listOf(
                JudgeSheetGroup(
                    entryId = entryId,
                    style = row.style,
                    reviews = reviews,
                    showJudgeNames = publication.competition.showJudgeNames,
                ),
            ),
            locale,
        )
    }

    private fun PublishedReview.publishedRoundId() = roundId?.toString() ?: roundName?.let { "legacy:$it" }

    private fun CompetitionResultRow.category() = JudgingCategory(versionId = style.versionId, number = style.categoryNumber)
}
