package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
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
    private val roundInfoRepository: JudgingRoundInfoRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val siteRepository: JudgingSiteRepository,
    private val roundValidator: JudgingRoundValidator,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
) {
    fun createRound(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingRoundWrite,
    ): JudgingRound {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        siteRepository.syncSites(competitionId)
        (val id, val versionId1 = versionId, val categoryNumber) =
            siteRepository.site(competitionId = competitionId, siteId = body.siteId, activeOnly = true) ?: throw notFound()
        val chosen = distinctIds(body.entryIds)
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val competitionEntries =
            allEntries.filter { it.disqualificationComment == null }.associateBy { entry -> checkNotNull(entry.id) { "Persisted competition entry must have an ID" } }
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

    fun deleteRound(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        (val closed, val hasScoredAssignments) = roundInfoRepository.roundPolicy(competitionId = competitionId, roundId = roundId) ?: throw notFound()
        if (closed || hasScoredAssignments) {
            throw conflict(backendText("backendOnlyUnscoredRoundsDeletable"))
        }
        roundCommands.deleteRound(roundId)
        siteRepository.syncSites(competitionId)
    }

    fun closeRound(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        statusPolicy.requireCompetitionStatus(competition, CompetitionStatus.JUDGING)
        val round = roundDetailRepository.round(competitionId = competitionId, roundId = roundId, includePanelMembers = true) ?: throw notFound()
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

    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
