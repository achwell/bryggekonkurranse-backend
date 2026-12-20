package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toModel
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgeReview
import no.bryggerkonkurranse.model.JudgingEntry
import no.bryggerkonkurranse.model.JudgingJudge
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundInfo
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingWorkspace
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.OrganizerAssignment
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingSiteRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class JudgingWorkspaceService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val panelRepository: JudgingPanelRepository,
    private val siteRepository: JudgingSiteRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
) {
    fun workspace(
        competitionId: UUID,
        actorId: UUID,
    ): JudgingWorkspace {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId, lock = false)
        val sites = siteRepository.sites(competitionId)
        val rounds = roundDetailRepository.rounds(competitionId)
        val information = roundInfo(sites = sites, rounds = rounds)
        val entriesInCompetition = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val eligibility = JudgingEligibility(entries = entriesInCompetition, rounds = rounds)
        val judgeNumbers = judgeNumbers.judgeNumbers(competitionId)
        val organizationId = competition.organization?.id
        val judges =
            organizationId
                ?.let { users.findAllWithOrganizationRole(OrganizationRole.JUDGE, it) }
                .orEmpty()
                .filter { it.judgeActive }
                .map { it.toJudge(number = judgeNumbers[it.id]) }
        val grouped = assignments.findAllByEntryCompetitionId(competitionId).groupBy { it.entry.id }
        val beers =
            entriesInCompetition.map { entry ->
                val entryId = checkNotNull(entry.id)
                JudgingEntry(
                    id = entryId,
                    name = entry.name,
                    style = entry.style.toModel(),
                    assignments =
                        grouped[entryId]
                            .orEmpty()
                            .map { assignment ->
                                val ineligible =
                                    eligibility.ineligibleForAssignment(
                                        entryId = entryId,
                                        roundId = assignment.roundId,
                                        judgeId = checkNotNull(assignment.judge.id),
                                    )
                                assignment.toOrganizerAssignment(
                                    round = information[assignment.roundId],
                                    ineligible = ineligible,
                                    judgeNumber = judgeNumbers[assignment.judge.id],
                                )
                            }.sortedBy { it.judge.name },
                    ineligibleJudgeIds =
                        judges.map { it.id }.filter {
                            it in eligibility.ineligibleForCategory(entry.catalogStyle.category())
                        },
                    disqualificationComment = entry.disqualificationComment,
                )
            }
        val roundsWithEligibility =
            rounds.map { round ->
                val ineligible = eligibility.ineligibleForOverallRound(round.id)
                round.copy(ineligibleJudgeIds = judges.map { it.id }.filter { it in ineligible })
            }
        val activeCategories = entriesInCompetition.map { it.catalogStyle.category() }.toSet()
        val [activeSites, inactiveSites] =
            sites.partition { (val versionId, val categoryNumber) ->
                JudgingCategory(versionId = versionId, number = categoryNumber) in activeCategories
            }
        val roundSiteIds = rounds.map { it.siteId }.toSet()
        return JudgingWorkspace(
            judges = judges,
            entries = beers,
            sites = activeSites,
            rounds = roundsWithEligibility,
            historicalSites = inactiveSites.filter { it.id in roundSiteIds },
            disqualificationAllowed = !competition.judgingStarted,
            panels = panelRepository.panels(competitionId),
        )
    }

    private fun User.toJudge(number: Int?) = JudgingJudge(id = checkNotNull(id), name = displayName, judgeNumber = number)

    private fun JudgingAssignment.review() =
        score?.let {
            JudgeReview(score = it, feedback = feedback, sheet = sheet, date = sheet?.date ?: reviewDate)
        }

    private fun JudgingAssignment.toOrganizerAssignment(
        round: JudgingRoundInfo?,
        ineligible: Boolean,
        judgeNumber: Int?,
    ) = OrganizerAssignment(
        id = checkNotNull(id),
        judge = judge.toJudge(number = judgeNumber),
        ineligible = ineligible,
        review = review(),
        round = round,
    )

    private fun roundInfo(
        sites: List<JudgingSite>,
        rounds: List<JudgingRound>,
    ): Map<UUID, JudgingRoundInfo> {
        val sitesById = sites.associateBy { it.id }
        return rounds.associate { (val id, val siteId, val stage, val name, val closed) ->
            id to JudgingRoundInfo(id = id, name = name, siteName = sitesById.getValue(siteId).name, stage = stage, closed = closed)
        }
    }

}
