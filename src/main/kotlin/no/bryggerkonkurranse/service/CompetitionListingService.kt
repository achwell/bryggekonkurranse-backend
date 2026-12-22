package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toDetails

import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionListingService(
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
    private val users: UserRepository,
    private val judgingProgress: JudgingProgressRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val access: CompetitionAccessService,
    private val assignments: JudgingAssignmentRepository,
) {
    fun get(id: UUID, actorId: UUID): CompetitionDetails {
        val competition = access.visibleCompetition(id, actorId).competition
        return competition.toDetails(
            guidelineSettings.defaultGuidelineId(),
            entries.existsByCompetitionId(id),
            judgingProgress.hasJudgingBeenDone(id),
            judgingProgress.readyForJudging(id),
        )
    }

    private fun user(id: UUID) = users.findById(id).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }

    fun judgeAssignmentCompetitionIds(actorId: UUID): Set<UUID> {
        user(actorId)
        return assignments.findAssignedCompetitionIds(actorId)
    }

    fun list(
        actorId: UUID,
        organizationId: UUID?,
    ): List<CompetitionDetails> {
        val actor = user(actorId)
        if (organizationId != null && !actor.isMaster() &&
            actor.organizations.none { it.organization.id == organizationId }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val defaultId = guidelineSettings.defaultGuidelineId()
        val allCompetitions =
            competitions.findAllByOrderByNameAsc().filter {
                it.organization?.locked != true &&
                    (actor.isMaster() || it.openToAllBrewers || (organizationId != null && it.organization?.id == organizationId))
            }
        if (allCompetitions.isEmpty()) return emptyList()
        val competitionIds = allCompetitions.mapNotNull { it.id }.toSet()
        val competitionIdsWithEntries = entries.findCompetitionIdsWithEntries(competitionIds)
        val competitionIdsWithJudgingDone = judgingProgress.competitionsWithJudgingDone(competitionIds)
        val readyIds = judgingProgress.competitionsReadyForJudging(competitionIds)
        val brewerIds = entries.findCompetitionIdsForBrewer(actorId, competitionIds)
        val judgedIds = assignments.findJudgedCompetitionIds(actorId)
        val adminOrganizations =
            actor.organizations
                .filter { it.role == OrganizationRole.ADMIN }
                .map { it.organization.id }
                .toSet()
        return allCompetitions
            .filter { competition ->
                competition.status != CompetitionStatus.ARCHIVED || actor.isMaster() ||
                    competition.organization?.id?.let { it in adminOrganizations } == true ||
                    competition.id in brewerIds || competition.id in judgedIds
            }.map { competition ->
                val competitionId = checkNotNull(competition.id)
                competition.toDetails(
                    defaultId,
                    competitionId in competitionIdsWithEntries,
                    competitionId in competitionIdsWithJudgingDone,
                    competitionId in readyIds,
                )
            }
    }

}
