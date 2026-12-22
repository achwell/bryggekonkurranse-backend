package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class JudgingRoundDeletionService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val roundCommands: JudgingRoundCommandRepository,
    private val roundInfo: JudgingRoundInfoRepository,
    private val siteCommands: JudgingSiteCommandRepository,
) {
    fun deleteRound(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
    ) {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId)
        statusPolicy.requireCompetitionStatus(
            competition,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )
        (val closed, val hasScoredAssignments) = roundInfo.roundPolicy(competitionId = competitionId, roundId = roundId) ?: throw notFound()
        if (closed || hasScoredAssignments) {
            throw conflict(backendText("backendOnlyUnscoredRoundsDeletable"))
        }
        roundCommands.deleteRound(roundId)
        siteCommands.syncSites(competitionId)
    }

    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
