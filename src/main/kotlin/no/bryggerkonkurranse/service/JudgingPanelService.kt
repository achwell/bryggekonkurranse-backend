package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingPanelCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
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
class JudgingPanelService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val roundCommands: JudgingRoundCommandRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val siteRepository: JudgingSiteRepository,
    private val panelRepository: JudgingPanelRepository,
    private val panelCommands: JudgingPanelCommandRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
) {
    fun updateSite(
        competitionId: UUID,
        actorId: UUID,
        siteId: UUID,
        body: JudgingSiteWrite,
    ): JudgingSite {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        val site = siteRepository.site(competitionId = competitionId, siteId = siteId, activeOnly = true) ?: throw notFound()
        val judgeIds = distinctIds(body.judgeIds)
        val judges = requireJudges(ids = judgeIds, organizationId = competition.organization?.id, requireActive = false)

        val activeJudges = assignments.findJudgeIdsAssignedToOpenRounds(competitionId = competitionId, siteId = siteId).map(UUID::fromString).toSet()
        if (!judgeIds.containsAll(activeJudges)) {
            throw conflict(backendText("backendJudgeHasOpenAssignment"))
        }
        if (judges.any { it.id !in site.judgeIds && !it.judgeActive }) {
            throw invalid(backendText("backendSelectJudgesRole"))
        }
        siteRepository.updateSite(siteId = siteId, name = body.name.trim(), judges = judgeIds)
        return site.copy(name = body.name.trim(), judgeIds = judgeIds.toList())
    }

    fun createPanel(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingPanelWrite,
    ): JudgingPanel {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        val judgeIds = distinctIds(body.judgeIds)
        val name = body.name.trim()
        requireJudges(ids = judgeIds, organizationId = competition.organization?.id, minimum = 2)
        val existingSites = if (body.siteId == null) siteRepository.sites(competitionId) else emptyList()
        (val siteId = id, val name1 = name) = if (body.siteId != null) {
            siteRepository.site(competitionId = competitionId, siteId = body.siteId) ?: throw notFound()
        } else {
            existingSites.firstOrNull() ?: siteRepository.ensureSiteForPanel(competitionId)
            ?: throw invalid(backendText("backendSelectSiteCategory"))
        }
        if (body.siteId == null && existingSites.isEmpty()) siteRepository.updateSite(siteId = siteId, name = name1, judges = judgeIds.toSet())
        if (panelRepository.panelNameTaken(competitionId = competitionId, name = name)) {
            throw conflict(backendText("backendPanelNameTaken"))
        }
        return JudgingPanel(id = UUID.randomUUID(), siteId = siteId, name = name, judgeIds = judgeIds.toList())
            .also { panelCommands.insertPanel(competitionId = competitionId, panel = it) }
    }

    fun updatePanel(
        competitionId: UUID,
        actorId: UUID,
        panelId: UUID,
        body: JudgingPanelWrite,
    ): JudgingPanel {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        val name = body.name.trim()
        (val current = panel, val nameTaken) = panelRepository.panelForUpdate(competitionId = competitionId, panelId = panelId, requestedName = name) ?: throw notFound()
        val requestedSiteId = body.siteId ?: current.siteId
        val site = requestedSiteId?.let { id -> siteRepository.site(competitionId = competitionId, siteId = id) ?: throw notFound() }
        val judgeIds = distinctIds(body.judgeIds)
        val judges = requireJudges(ids = judgeIds, organizationId = competition.organization?.id, minimum = 2, requireActive = false)
        if (judges.any { it.id !in current.judgeIds && !it.judgeActive }) {
            throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        }
        if (nameTaken) {
            throw conflict(backendText("backendPanelNameTaken"))
        }
        return current.copy(siteId = site?.id, name = name, judgeIds = judgeIds.toList()).also(panelCommands::updatePanel)
    }

    fun deletePanel(
        competitionId: UUID,
        actorId: UUID,
        panelId: UUID,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        if (panelCommands.deletePanel(competitionId = competitionId, panelId = panelId) == 0) throw notFound()
    }

    fun assignPanel(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
        panelId: UUID,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        val round = roundDetailRepository.round(competitionId = competitionId, roundId = roundId) ?: throw notFound()
        val siteId = round.siteId
        val closed = round.closed
        val entryIds = round.entryIds
        if (closed) throw conflict(backendText("backendRoundClosed"))

        val panel = panelRepository.panel(competitionId = competitionId, panelId = panelId) ?: throw notFound()
        if (panel.siteId != null && panel.siteId != siteId) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        val judgeIds = panel.judgeIds.toSet()
        val site = siteRepository.site(competitionId = competitionId, siteId = siteId) ?: throw notFound()
        val judges = requireJudges(ids = judgeIds, organizationId = competition.organization?.id, minimum = 2, errorKey = "backendPanelNeedsTwoSiteJudges")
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
        roundCommands.assignPanel(roundId = roundId, panel = panel)
    }

    private fun distinctIds(ids: List<UUID>): Set<UUID> =
        ids.toSet().also {
            if (it.size != ids.size) throw invalid(backendText("backendDuplicateSelection"))
        }

    private fun findJudges(
        ids: Set<UUID>,
        organizationId: UUID?,
    ) =
        if (ids.isEmpty() || organizationId == null) {
            emptyList()
        } else {
            users.findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, organizationId, ids)
        }

    private fun requireJudges(
        ids: Set<UUID>,
        organizationId: UUID?,
        minimum: Int = 0,
        errorKey: String = "backendSelectJudgesRole",
        requireActive: Boolean = true,
    ) = findJudges(ids = ids, organizationId = organizationId).also { judges ->
        if (ids.size < minimum || judges.size != ids.size) throw invalid(backendText(errorKey))
        if (requireActive && judges.any { !it.judgeActive }) throw invalid(backendText(errorKey))
    }

    private fun manageableCompetition(
        competitionId: UUID,
        actorId: UUID,
    ) = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId)

    private fun requireNotArchived(competition: Competition) {
        statusPolicy.requireCompetitionStatus(
            competition,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )
    }

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message)

    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
