package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.repository.BeerEntryRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

class BeerEntryUpdateServiceTest {
    @Test
    fun `delegates to field updates when the style stays the same`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val styleId = UUID.randomUUID()
        val entry = entry(entryId, styleId)
        val entries = ownEntryRepository(competitionId, brewerId, entryId, entry)
        val fieldUpdates = mockk<BeerEntryFieldUpdateService>(relaxed = true)
        val styleChanges = mockk<BeerEntryStyleChangeService>(relaxed = true)
        val service = service(entries, fieldUpdates, styleChanges, competitionId, brewerId)
        val body = BeerEntryWrite(name = "  Updated name  ", description = "  Updated description  ", styleId = styleId)

        (val name, val description) = service.update(competitionId, brewerId, entryId, body)

        assertEquals("Updated name", name)
        assertEquals("Updated description", description)
        verify { fieldUpdates.updateMeasurementsAndFields(entry, body) }
        verify(exactly = 0) { styleChanges.changeStyle(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `delegates to style change when the requested style differs`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val entry = entry(entryId, UUID.randomUUID())
        val entries = ownEntryRepository(competitionId, brewerId, entryId, entry)
        val fieldUpdates = mockk<BeerEntryFieldUpdateService>(relaxed = true)
        val styleChanges = mockk<BeerEntryStyleChangeService>(relaxed = true)
        val service = service(entries, fieldUpdates, styleChanges, competitionId, brewerId)
        val body = BeerEntryWrite(name = "Updated", styleId = UUID.randomUUID())

        service.update(competitionId, brewerId, entryId, body)

        verify { styleChanges.changeStyle(entry, any(), competitionId, brewerId, entryId, body) }
        verify(exactly = 0) { fieldUpdates.updateMeasurementsAndFields(any(), any()) }
    }

    private fun service(
        entries: BeerEntryRepository,
        fieldUpdates: BeerEntryFieldUpdateService,
        styleChanges: BeerEntryStyleChangeService,
        competitionId: UUID,
        brewerId: UUID,
    ): BeerEntryUpdateService {
        val competition = mockk<no.bryggerkonkurranse.entity.Competition>()
        val context = mockk<BeerEntryCommandContext>()
        every { context.competition } returns competition
        val access =
            mockk<BeerEntryCommandAccessService> {
                every { requireWritableContext(competitionId, brewerId) } returns
                    context
            }
        return BeerEntryUpdateService(entries, access, fieldUpdates, styleChanges)
    }

    private fun ownEntryRepository(
        competitionId: UUID,
        brewerId: UUID,
        entryId: UUID,
        entry: BeerEntry,
    ) = mockk<BeerEntryRepository> {
        every { findByIdAndCompetitionIdAndBrewerId(entryId, competitionId, brewerId) } returns entry
    }

    private fun entry(
        entryId: UUID,
        styleId: UUID,
    ): BeerEntry {
        val style =
            mockk<BeerStyle>(relaxed = true) {
                every { id } returns styleId
                every { entryFields } returns mutableListOf()
            }
        return mockk<BeerEntry>(relaxed = true) {
            every { id } returns entryId
            every { name } returns "Updated name"
            every { description } returns "Updated description"
            every { catalogStyle } returns style
            every { this@mockk.style } returns
                RegisteredBeerStyle(styleId, UUID.randomUUID(), "Guideline", "2026", 1, "Category", "A", "Style")
            every { beverageType } returns BeverageType.BEER
            every { fieldValues } returns mutableListOf()
        }
    }
}
