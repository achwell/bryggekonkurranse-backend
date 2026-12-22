package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class JudgingRoundClosingService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val roundCommands: JudgingRoundCommandRepository,
    private val roundDetails: JudgingRoundDetailsRepository,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
) {
    fun closeRound(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
    ) {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId)
        statusPolicy.requireCompetitionStatus(competition, CompetitionStatus.JUDGING)
        val round = roundDetails.round(competitionId = competitionId, roundId = roundId, includePanelMembers = true) ?: throw notFound()
        if (round.closed) return
        val reviews = assignments.findAllByRoundId(round.id)
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val entriesById = allEntries.associateBy { it.id }
        val activeEntryIds = round.entryIds.filter { entryId -> entriesById[entryId]?.disqualificationComment == null }
        val activeReviews = reviews.filter { it.entry.disqualificationComment == null }
        if (activeReviews.any { it.score == null } || !activeReviews.map { it.entry.id }.toSet().containsAll(activeEntryIds)) {
            throw conflict(backendText("backendRoundNeedsCompletedAssignments"))
        }
        if (round.panelManaged && activeEntryIds.isNotEmpty()) {
            val judgesByEntry = activeReviews.groupBy { it.entry.id }
            val panel = round.panelJudgeIds.toSet()
            if (panel.size < 2 ||
                activeEntryIds.any { entryId -> judgesByEntry[entryId].orEmpty().map { it.judge.id }.toSet() != panel }
            ) {
                throw conflict(backendText("backendRoundNeedsCompletedAssignments"))
            }
        }
        val eligibility = JudgingEligibility(entries = allEntries, rounds = listOf(round))
        if (activeReviews.any {
                eligibility.ineligibleForAssignment(
                    entryId = checkNotNull(it.entry.id),
                    roundId = roundId,
                    judgeId = checkNotNull(it.judge.id),
                )
            }
        ) {
            throw conflict(backendText("backendRemoveIneligibleAssignments"))
        }
        roundCommands.closeRound(roundId)
    }

    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
