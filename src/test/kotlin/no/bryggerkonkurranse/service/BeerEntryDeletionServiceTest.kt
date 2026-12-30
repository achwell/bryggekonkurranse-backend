package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class BeerEntryDeletionServiceTest {
    @Test
    fun `deletes an owned entry and synchronizes judging sites`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val entry = mockk<BeerEntry>()
        val entries =
            mockk<BeerEntryRepository>(relaxed = true) {
                every { findByIdAndCompetitionIdAndBrewerId(entryId, competitionId, brewerId) } returns entry
            }
        val sites = mockk<JudgingSiteCommandRepository>(relaxed = true)
        val service =
            BeerEntryDeletionService(
                entries = entries,
                commandAccess =
                    mockk {
                        every { requireWritableContext(competitionId, brewerId) } returns mockk()
                    },
                judgingSites = sites,
            )

        service.delete(competitionId, brewerId, entryId)

        verify { entries.delete(entry) }
        verify { entries.flush() }
        verify { sites.syncSites(competitionId) }
    }

    @Test
    fun `checks writable context before looking up the entry`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val entries = mockk<BeerEntryRepository>(relaxed = true)
        val access =
            mockk<BeerEntryCommandAccessService> {
                every { requireWritableContext(competitionId, brewerId) } throws ResponseStatusException(HttpStatus.CONFLICT)
            }
        val service = BeerEntryDeletionService(entries, access, mockk<JudgingSiteCommandRepository>(relaxed = true))

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.delete(competitionId, brewerId, entryId)
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { entries.findByIdAndCompetitionIdAndBrewerId(any(), any(), any()) }
    }
}
