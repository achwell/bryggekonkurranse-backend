package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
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
class JudgingSiteService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val sites: JudgingSiteRepository,
    private val siteCommands: JudgingSiteCommandRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
) {
    fun updateSite(
        competitionId: UUID,
        actorId: UUID,
        siteId: UUID,
        body: JudgingSiteWrite,
    ): JudgingSite {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId)
        statusPolicy.requireCompetitionStatus(
            competition,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )
        val site = sites.site(competitionId = competitionId, siteId = siteId, activeOnly = true) ?: throw notFound()
        val judgeIds = body.judgeIds.toSet()
        if (judgeIds.size != body.judgeIds.size) throw invalid(backendText("backendDuplicateSelection"))
        val organizationId = competition.organization?.id
        val judges =
            if (judgeIds.isEmpty() || organizationId == null) {
                emptyList()
            } else {
                users.findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, organizationId, judgeIds)
            }
        if (judges.size != judgeIds.size) throw invalid(backendText("backendSelectJudgesRole"))

        val activeJudges =
            assignments
                .findJudgeIdsAssignedToOpenRounds(competitionId = competitionId, siteId = siteId)
                .map(UUID::fromString)
                .toSet()
        if (!judgeIds.containsAll(activeJudges)) throw conflict(backendText("backendJudgeHasOpenAssignment"))
        if (judges.any { it.id !in site.judgeIds && !it.judgeActive }) throw invalid(backendText("backendSelectJudgesRole"))

        val name = body.name.trim()
        siteCommands.updateSite(siteId = siteId, name = name, judges = judgeIds)
        return site.copy(name = name, judgeIds = judgeIds.toList())
    }

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message)

    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
