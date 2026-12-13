package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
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
    private val competitionService: CompetitionService,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val users: UserRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val judgeSheetPdf: JudgeSheetPdf,
) {
    private fun entrantCategories(
        competitionId: UUID,
        brewerId: UUID,
    ): Set<JudgingCategory> =
        entries.findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(competitionId, brewerId).map { it.catalogStyle.category() }.toSet()

    fun downloadClosedRoundJudgeSheets(
        competitionId: UUID,
        roundId: UUID,
        entryId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        val notFound = ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!actor.isMaster() && Role.BREWER !in actor.roles) throw notFound
        val entry =
            entries
                .findByIdAndCompetitionId(entryId, competitionId)
                ?.takeIf { it.disqualificationComment == null } ?: throw notFound
        if (!actor.isMaster() && entry.brewer.id != actorId && (
                !entry.competition.shareCategoryReviews ||
                    entry.catalogStyle.category() !in entrantCategories(competitionId, actorId)
            )
        ) {
            throw notFound
        }
        val rounds = judgingPlan.rounds(competitionId)
        val round = rounds.firstOrNull { round -> round.id == roundId && round.closed } ?: throw notFound
        val eligibility = JudgingEligibility(entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds)
        val judgeNumbers = judgingPlan.judgeNumbers(competitionId)
        val reviews =
            entry.judgingAssignments
                .filter {
                    it.roundId == roundId && it.score != null && it.sheet != null &&
                        !eligibility.ineligibleForAssignment(entryId, roundId, checkNotNull(it.judge.id))
                }.sortedBy { it.id }
                .map { it.toPublishedReview(round, judgeNumbers) }
        if (reviews.isEmpty()) throw notFound
        return judgeSheetPdf.render(
            entry.competition.name,
            listOf(JudgeSheetGroup(entryId, entry.style, reviews, entry.competition.showJudgeNames)),
            locale,
        )
    }

    fun downloadJudgeSheets(
        competitionId: UUID,
        entryId: UUID,
        actorId: UUID,
        locale: Locale,
        roundId: String? = null,
    ): ByteArray {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (!actor.isMaster() && Role.BREWER !in actor.roles) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val row =
            publication.rows.firstOrNull { it.entryId == entryId && !it.disqualified }
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!actor.isMaster() && row.brewerId != actorId && (
                !publication.competition.shareCategoryReviews ||
                    row.category() !in entrantCategories(competitionId, actorId)
            )
        ) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        val reviews = row.reviews.filter { it.sheet != null && (roundId == null || it.publishedRoundId() == roundId) }
        if (reviews.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(
            publication.competition.name,
            listOf(JudgeSheetGroup(entryId, row.style, reviews, publication.competition.showJudgeNames)),
            locale,
        )
    }

    fun downloadCompetitionJudgeSheets(
        competitionId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray {
        val competition = competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val groups =
            publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId })).mapNotNull { row ->
                val reviews = row.reviews.filter { it.sheet != null }
                if (reviews.isEmpty()) null else JudgeSheetGroup(row.entryId, row.style, reviews, competition.showJudgeNames)
            }
        if (groups.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(competition.name, groups, locale)
    }

    private fun JudgingAssignment.toPublishedReview(
        round: JudgingRound,
        judgeNumbers: Map<UUID, Int>,
    ) = PublishedReview(
        checkNotNull(score),
        feedback,
        round.name,
        sheet,
        reviewDate,
        round.id,
        round.stage,
        judge.displayName,
        judgeNumbers[judge.id],
    )

    private fun PublishedReview.publishedRoundId() = roundId?.toString() ?: roundName?.let { "legacy:$it" }

    private fun CompetitionResultRow.category() = JudgingCategory(style.versionId, style.categoryNumber)
}
