package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class BeerEntryDeletionService(
    private val entries: BeerEntryRepository,
    private val commandAccess: BeerEntryCommandAccessService,
    private val judgingSites: JudgingSiteCommandRepository,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun delete(
        competitionId: UUID,
        brewerId: UUID,
        entryId: UUID,
    ) {
        commandAccess.requireWritableContext(competitionId, brewerId)
        val entry = entries.findOwnEntry(competitionId = competitionId, brewerId = brewerId, entryId = entryId)
        entries.delete(entry)
        entries.flush()
        judgingSites.syncSites(competitionId)
    }
}
