package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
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
class JudgingRoundService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val roundCommands: JudgingRoundCommandRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val siteRepository: JudgingSiteRepository,
    private val siteCommands: JudgingSiteCommandRepository,
    private val roundValidator: JudgingRoundValidator,
    private val entries: BeerEntryRepository,
) {
    fun createRound(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingRoundWrite,
    ): JudgingRound {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        siteCommands.syncSites(competitionId)
        (val id, val versionId1 = versionId, val categoryNumber) =
            siteRepository.site(competitionId = competitionId, siteId = body.siteId, activeOnly = true) ?: throw notFound()
        val chosen = distinctIds(body.entryIds)
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val competitionEntries =
            allEntries
                .filter {
                    it.disqualificationComment == null
                }.associateBy { entry -> checkNotNull(entry.id) { "Persisted competition entry must have an ID" } }
        val rounds = roundDetailRepository.rounds(competitionId, includePanelMembers = false)
        val context =
            JudgingRoundValidator.Context(
                stage = body.stage,
                stages = competition.stages(),
                rounds = rounds,
                siteId = id,
                versionId = versionId1,
                categoryNumber = categoryNumber,
                chosenEntryIds = chosen,
                nonDisqualifiedEntries = competitionEntries,
                allEntries = allEntries,
            )
        roundValidator.validate(context)
        competition.judgingStarted = true
        return JudgingRound(
            id = UUID.randomUUID(),
            siteId = id,
            stage = body.stage,
            name = body.name.trim(),
            closed = false,
            entryIds = chosen.toList(),
            panelJudgeIds = emptyList(),
        ).also(roundCommands::insertRound)
    }

    private fun distinctIds(ids: List<UUID>): Set<UUID> =
        ids.toSet().also {
            if (it.size != ids.size) throw invalid(backendText("backendDuplicateSelection"))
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

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
