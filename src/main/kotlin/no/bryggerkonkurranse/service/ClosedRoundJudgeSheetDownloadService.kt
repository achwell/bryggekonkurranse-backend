package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.Locale
import java.util.UUID

@Service
@Transactional(readOnly = true)
class ClosedRoundJudgeSheetDownloadService(
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val competitionAccess: CompetitionAccessService,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
    private val judgeSheetPdf: JudgeSheetPdf,
) {
    fun download(
        competitionId: UUID,
        roundId: UUID,
        entryId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray {
        val actor = users.findWithRolesById(actorId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val notFound = ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!actor.isMaster() && Role.BREWER !in actor.roles) throw notFound
        competitionAccess.visibleCompetition(competitionId, actorId)
        val entry =
            entries
                .findForJudgeSheetByIdAndCompetitionId(id = entryId, competitionId = competitionId)
                ?.takeIf { it.disqualificationComment == null } ?: throw notFound
        if (!actor.isMaster() && entry.brewer.id != actorId && (
                !entry.competition.shareCategoryReviews ||
                    entry.catalogStyle.category() !in entries.entrantCategories(competitionId = competitionId, brewerId = actorId)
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
        val numbers = judgeNumbers.judgeNumbersFor(competitionId, eligibleAssignments.mapNotNull { it.judge.id }.toSet())
        val reviews = eligibleAssignments.map { it.toPublishedReview(round, numbers) }
        return judgeSheetPdf.render(
            entry.competition.name,
            listOf(JudgeSheetGroup(entryId, entry.style, reviews, entry.competition.showJudgeNames)),
            locale,
        )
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
}
