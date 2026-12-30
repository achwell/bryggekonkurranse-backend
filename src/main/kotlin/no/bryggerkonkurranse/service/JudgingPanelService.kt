package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.repository.JudgingPanelCommandRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import no.bryggerkonkurranse.repository.JudgingSiteRepository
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
    private val siteRepository: JudgingSiteRepository,
    private val siteCommands: JudgingSiteCommandRepository,
    private val panelRepository: JudgingPanelRepository,
    private val panelCommands: JudgingPanelCommandRepository,
    private val judgeValidator: JudgingPanelJudgeValidator,
) {
    fun createPanel(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingPanelWrite,
    ): JudgingPanel {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        val judgeIds = judgeValidator.distinctIds(body.judgeIds)
        val name = body.name.trim()
        judgeValidator.requireJudges(ids = judgeIds, organizationId = competition.organization?.id, minimum = 2)
        val existingSites = if (body.siteId == null) siteRepository.sites(competitionId) else emptyList()
        (val siteId = id, val name1 = name) =
            if (body.siteId != null) {
                siteRepository.site(competitionId = competitionId, siteId = body.siteId) ?: throw notFound()
            } else {
                existingSites.firstOrNull() ?: siteCommands.ensureSiteForPanel(competitionId)
                    ?: throw invalid(backendText("backendSelectSiteCategory"))
            }
        if (body.siteId == null &&
            existingSites.isEmpty()
        ) {
            siteCommands.updateSite(siteId = siteId, name = name1, judges = judgeIds.toSet())
        }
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
        (val current = panel, val nameTaken) =
            panelRepository.panelForUpdate(competitionId = competitionId, panelId = panelId, requestedName = name)
                ?: throw notFound()
        val requestedSiteId = body.siteId ?: current.siteId
        val site = requestedSiteId?.let { id -> siteRepository.site(competitionId = competitionId, siteId = id) ?: throw notFound() }
        val judgeIds = judgeValidator.distinctIds(body.judgeIds)
        val judges =
            judgeValidator.requireJudges(ids = judgeIds, organizationId = competition.organization?.id, minimum = 2, requireActive = false)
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
