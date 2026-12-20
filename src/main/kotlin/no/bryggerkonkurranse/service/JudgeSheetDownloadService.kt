package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundQueryRepository
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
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
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val roundQueries: JudgingRoundQueryRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
    private val judgeSheetPdf: JudgeSheetPdf,
) {
    private fun entrantCategories(
        competitionId: UUID,
        brewerId: UUID,
    ): Set<JudgingCategory> =
        entries
            .findUsedCategoriesByCompetitionAndBrewer(competitionId = competitionId, brewerId = brewerId)
            .map { (versionId, categoryNumber) -> JudgingCategory(versionId = versionId, number = categoryNumber) }
            .toSet()

    fun downloadClosedRoundJudgeSheets(
        competitionId: UUID,
        roundId: UUID,
        entryId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray {
        val actor = users.findWithRolesById(actorId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val notFound = ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!actor.isMaster() && Role.BREWER !in actor.roles) throw notFound
        val entry =
            entries
                .findForJudgeSheetByIdAndCompetitionId(id = entryId, competitionId = competitionId)
                ?.takeIf { it.disqualificationComment == null } ?: throw notFound
        if (!actor.isMaster() && entry.brewer.id != actorId && (
                !entry.competition.shareCategoryReviews ||
                    entry.catalogStyle.category() !in entrantCategories(competitionId = competitionId, brewerId = actorId)
            )
        ) {
            throw notFound
        }
        val rounds = roundDetailRepository.rounds(competitionId, includePanelMembers = false)
        val round = rounds.firstOrNull { (val id, val closed) -> id == roundId && closed } ?: throw notFound
        val eligibility = JudgingEligibility(entries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds = rounds)
        val eligibleAssignments =
            assignments
                .findAllByEntryIdAndRoundIdOrderByIdAsc(entryId = entryId, roundId = roundId)
                .filter {
                    it.score != null && it.sheet != null &&
                        !eligibility.ineligibleForAssignment(entryId = entryId, roundId = roundId, judgeId = checkNotNull(it.judge.id))
                }
        if (eligibleAssignments.isEmpty()) throw notFound
        val judgeNumbers = judgeNumbers.judgeNumbersFor(competitionId, eligibleAssignments.mapNotNull { it.judge.id }.toSet())
        val reviews = eligibleAssignments.map { it.toPublishedReview(round, judgeNumbers) }
        return judgeSheetPdf.render(
            entry.competition.name,
            listOf(
                JudgeSheetGroup(
                    entryId = entryId,
                    style = entry.style,
                    reviews = reviews,
                    showJudgeNames = entry.competition.showJudgeNames,
                ),
            ),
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
        val actor = users.findWithRolesById(actorId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (!actor.isMaster() && Role.BREWER !in actor.roles) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val publication = publications.findWithRowsAndCompetitionByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val row =
            publication.rows.firstOrNull { it.entryId == entryId && !it.disqualified }
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!actor.isMaster() && row.brewerId != actorId && (
                !publication.competition.shareCategoryReviews ||
                    row.category() !in entrantCategories(competitionId = competitionId, brewerId = actorId)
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

    private fun CompetitionResultRow.category() = JudgingCategory(versionId = style.versionId, number = style.categoryNumber)
}
