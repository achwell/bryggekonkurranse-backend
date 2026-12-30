package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class BeerEntryCreationServiceTest {
    @Test
    fun `does not resolve style or save entry when registration rules reject creation`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val competition = mockk<Competition>()
        val brewer = mockk<User>()
        val rounds =
            mockk<JudgingRoundDetailsRepository> {
                every { rounds(competitionId, includePanelMembers = false) } returns emptyList()
            }
        val registration =
            mockk<BeerEntryRegistrationPolicy> {
                every { requireEntriesCanBeCreated(competition, emptyList()) } throws ResponseStatusException(HttpStatus.CONFLICT)
            }
        val styles = mockk<BeerEntryStyleService>()
        val entries = mockk<BeerEntryRepository>(relaxed = true)
        val service =
            BeerEntryCreationService(
                entries = entries,
                commandAccess =
                    mockk {
                        every { requireWritableContext(competitionId, brewerId) } returns BeerEntryCommandContext(brewer, competition)
                    },
                entryStyles = styles,
                submissions = mockk(),
                measurements = mockk(),
                judgeEligibility = mockk(),
                registrationPolicy = registration,
                rounds = rounds,
                judgingSites = mockk<JudgingSiteCommandRepository>(),
            )

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.create(competitionId, brewerId, BeerEntryWrite(name = "Entry", styleId = UUID.randomUUID()))
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { styles.resolveStyle(any(), any(), any()) }
        verify(exactly = 0) { entries.saveAndFlush(any()) }
    }
}
