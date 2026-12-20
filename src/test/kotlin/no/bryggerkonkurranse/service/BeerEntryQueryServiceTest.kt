package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional
import java.util.UUID

class BeerEntryQueryServiceTest {
    @Test
    fun `lists styles through the style service for an authorized brewer`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val competition = mockk<Competition>()
        val brewer = mockk<User> {
            every { isMaster() } returns false
            every { roles } returns mutableSetOf(Role.BREWER)
        }
        val users = mockk<UserRepository> {
            every { findById(brewerId) } returns Optional.of(brewer)
        }
        val competitions = mockk<CompetitionRepository> {
            every { findDetailsById(competitionId) } returns competition
        }
        val styles = mockk<BeerEntryStyleService> {
            every { listStyles(competition) } returns emptyList()
        }
        val service = queryService(users, competitions, styles)

        assertEquals(emptyList<Any>(), service.listStyles(competitionId, brewerId))

        verify { styles.listStyles(competition) }
    }

    @Test
    fun `does not query styles for an unauthenticated brewer`() {
        val brewerId = UUID.randomUUID()
        val users = mockk<UserRepository> {
            every { findById(brewerId) } returns Optional.empty()
        }
        val styles = mockk<BeerEntryStyleService>(relaxed = true)
        val service = queryService(users, mockk(relaxed = true), styles)

        val failure = assertThrows(ResponseStatusException::class.java) { service.listStyles(UUID.randomUUID(), brewerId) }

        assertEquals(HttpStatus.UNAUTHORIZED, failure.statusCode)
        verify(exactly = 0) { styles.listStyles(any()) }
    }

    private fun queryService(
        users: UserRepository,
        competitions: CompetitionRepository,
        styles: BeerEntryStyleService,
    ) =
        BeerEntryQueryService(
            entries = mockk<BeerEntryRepository>(relaxed = true),
            competitions = competitions,
            users = users,
            entryStyles = styles,
        )
}
