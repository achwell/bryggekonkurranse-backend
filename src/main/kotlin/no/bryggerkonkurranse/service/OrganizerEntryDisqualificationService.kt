package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class OrganizerEntryDisqualificationService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
) {
    fun disqualify(
        competitionId: UUID,
        actorId: UUID,
        entryId: UUID,
        body: DisqualificationWrite,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        if (competition.judgingStarted) throw conflict(backendText("backendDisqualificationLocked"))
        val entry = entries.findByIdAndCompetitionId(entryId, competitionId) ?: throw notFound()
        val comment = body.comment.trim()
        if (comment.isEmpty()) throw invalid(backendText("backendExplainDisqualification"))
        entry.disqualificationComment = comment
        publications.setEntryDisqualified(competitionId = competitionId, entryId = entryId, disqualified = true)
    }

    fun reinstate(
        competitionId: UUID,
        actorId: UUID,
        entryId: UUID,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competition)
        if (competition.judgingStarted) throw conflict(backendText("backendDisqualificationLocked"))
        val entry = entries.findByIdAndCompetitionId(entryId, competitionId) ?: throw notFound()
        entry.disqualificationComment = null
        publications.setEntryDisqualified(competitionId = competitionId, entryId = entryId, disqualified = false)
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
