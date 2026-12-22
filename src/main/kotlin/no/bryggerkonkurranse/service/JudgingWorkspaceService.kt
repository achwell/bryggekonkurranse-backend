package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class JudgingWorkspaceService(
    private val competitionAccess: CompetitionAccessService,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val panelRepository: JudgingPanelRepository,
    private val siteRepository: JudgingSiteRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
) {
    fun workspace(competitionId: UUID, actorId: UUID) =
        competitionAccess.manageableCompetition(id = competitionId, actorId = actorId, lock = false).let { competition ->
            val organizationId = competition.organization?.id
            JudgingWorkspaceAssembler.assemble(
                competition = competition,
                sites = siteRepository.sites(competitionId),
                rounds = roundDetailRepository.rounds(competitionId),
                entries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId),
                judges = organizationId?.let { users.findAllWithOrganizationRole(OrganizationRole.JUDGE, it) }.orEmpty(),
                assignments = assignments.findAllByEntryCompetitionId(competitionId),
                judgeNumbers = judgeNumbers.judgeNumbers(competitionId),
                panels = panelRepository.panels(competitionId),
            )
        }

}
