package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class JudgingPanelAssignmentService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val roundDetails: JudgingRoundDetailsRepository,
    private val sites: JudgingSiteRepository,
    private val panels: JudgingPanelRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val rounds: JudgingRoundCommandRepository,
    private val users: UserRepository,
) {
    fun assignPanel(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
        panelId: UUID,
    ) {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId)
        statusPolicy.requireCompetitionStatus(
            competition,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )
        val round = roundDetails.round(competitionId = competitionId, roundId = roundId) ?: throw notFound()
        val siteId = round.siteId
        val entryIds = round.entryIds
        if (round.closed) throw conflict(backendText("backendRoundClosed"))

        val panel = panels.panel(competitionId = competitionId, panelId = panelId) ?: throw notFound()
        if (panel.siteId != null && panel.siteId != siteId) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        val judgeIds = panel.judgeIds.toSet()
        val site = sites.site(competitionId = competitionId, siteId = siteId) ?: throw notFound()
        val judges = requireJudges(ids = judgeIds, organizationId = competition.organization?.id)
        if (!site.judgeIds.containsAll(judgeIds)) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))

        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val participants = allEntries.filter { it.id in entryIds && it.disqualificationComment == null }
        val eligibility = JudgingEligibility(entries = allEntries, rounds = listOf(round))
        if (participants.any { entry ->
                judgeIds.any { eligibility.ineligibleForAssignment(entryId = checkNotNull(entry.id), roundId = roundId, judgeId = it) }
            }
        ) {
            throw conflict(backendText("backendJudgeConflict"))
        }

        val current = assignments.findAllByRoundId(roundId)
        val removed = current.filter { it.judge.id !in judgeIds }
        if (removed.any { it.score != null }) throw conflict(backendText("backendPanelHasReviews"))
        val existing = current.groupBy { it.entry.id }.mapValues { [_, reviews] -> reviews.map { it.judge.id }.toSet() }
        assignments.deleteAll(removed)
        assignments.saveAll(
            participants.flatMap { entry ->
                judges.filter { it.id !in existing[entry.id].orEmpty() }.map { judge ->
                    JudgingAssignment(entry = entry, judge = judge, roundId = roundId)
                }
            },
        )
        judgeNumbers.registerJudgeNumbers(competitionId = competitionId, judgeIds = panel.judgeIds)
        rounds.assignPanel(roundId = roundId, panel = panel)
    }

    private fun requireJudges(ids: Set<UUID>, organizationId: UUID?): List<User> {
        if (ids.isEmpty() || organizationId == null) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        val judges = users.findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, organizationId, ids)
        if (ids.size < 2 || judges.size != ids.size || judges.any { !it.judgeActive }) {
            throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        }
        return judges
    }

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message)

    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
