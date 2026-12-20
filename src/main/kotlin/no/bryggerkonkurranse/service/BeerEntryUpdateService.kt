package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class BeerEntryUpdateService(
    private val entries: BeerEntryRepository,
    private val commandAccess: BeerEntryCommandAccessService,
    private val fieldUpdates: BeerEntryFieldUpdateService,
    private val styleChanges: BeerEntryStyleChangeService,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(
        competitionId: UUID,
        brewerId: UUID,
        entryId: UUID,
        body: BeerEntryWrite,
    ): BeerEntryDetails {
        val competition = commandAccess.requireWritableContext(competitionId, brewerId).competition
        val entry = entries.findOwnEntry(competitionId = competitionId, brewerId = brewerId, entryId = entryId)
        if (entry.catalogStyle.id != body.styleId) {
            styleChanges.changeStyle(entry, competition, competitionId, brewerId, entryId, body)
        } else {
            fieldUpdates.updateMeasurementsAndFields(entry, body)
        }
        entry.name = body.name.trim()
        entry.description = body.description?.trim()
        return entry.toDetails()
    }
}
