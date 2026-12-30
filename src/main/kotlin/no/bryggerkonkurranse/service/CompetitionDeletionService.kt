package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class CompetitionDeletionService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun delete(
        id: UUID,
        actorId: UUID,
    ) {
        val competition = competitionAccess.manageableCompetition(id = id, actorId = actorId)
        if (competition.status != CompetitionStatus.PLANNING) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionReadOnly"))
        }
        if (entries.existsByCompetitionId(id)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionHasEntries"))
        }
        competitions.delete(competition)
    }
}
