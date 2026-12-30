package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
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
    fun `lists styles through the style service after competition access check`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val competition = mockk<Competition>()
        val brewer = brewer(brewerId)
        val users = mockk<UserRepository> { every { findById(brewerId) } returns Optional.of(brewer) }
        val access =
            mockk<CompetitionAccessService> {
                every { visibleCompetition(competitionId, brewerId) } returns VisibleCompetitionContext(competition, brewer)
            }
        val styles = mockk<BeerEntryStyleService> { every { listStyles(competition) } returns emptyList() }

        assertEquals(emptyList<Any>(), queryService(users, access, styles).listStyles(competitionId, brewerId))

        verify { styles.listStyles(competition) }
        verify { access.visibleCompetition(competitionId, brewerId) }
    }

    @Test
    fun `does not query styles for an unauthenticated brewer`() {
        val brewerId = UUID.randomUUID()
        val users = mockk<UserRepository> { every { findById(brewerId) } returns Optional.empty() }
        val access = mockk<CompetitionAccessService>(relaxed = true)
        val styles = mockk<BeerEntryStyleService>(relaxed = true)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                queryService(users, access, styles).listStyles(UUID.randomUUID(), brewerId)
            }

        assertEquals(HttpStatus.UNAUTHORIZED, failure.statusCode)
        verify(exactly = 0) { access.visibleCompetition(any(), any()) }
        verify(exactly = 0) { styles.listStyles(any()) }
    }

    @Test
    fun `does not expose entry styles when competition is outside the brewer organization`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val brewer = brewer(brewerId)
        val users = mockk<UserRepository> { every { findById(brewerId) } returns Optional.of(brewer) }
        val access =
            mockk<CompetitionAccessService> {
                every { visibleCompetition(competitionId, brewerId) } throws ResponseStatusException(HttpStatus.NOT_FOUND)
            }
        val styles = mockk<BeerEntryStyleService>(relaxed = true)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                queryService(users, access, styles).listStyles(competitionId, brewerId)
            }

        assertEquals(HttpStatus.NOT_FOUND, failure.statusCode)
        verify(exactly = 0) { styles.listStyles(any()) }
    }

    @Test
    fun `does not list entries when competition is outside the brewer organization`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val brewer = brewer(brewerId)
        val users = mockk<UserRepository> { every { findById(brewerId) } returns Optional.of(brewer) }
        val access =
            mockk<CompetitionAccessService> {
                every { visibleCompetition(competitionId, brewerId) } throws ResponseStatusException(HttpStatus.NOT_FOUND)
            }
        val entries = mockk<BeerEntryRepository>(relaxed = true)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                queryService(users, access, mockk(relaxed = true), entries).list(competitionId, brewerId)
            }

        assertEquals(HttpStatus.NOT_FOUND, failure.statusCode)
        verify(exactly = 0) { entries.findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(any(), any()) }
    }

    private fun brewer(id: UUID) =
        mockk<User> {
            every { this@mockk.id } returns id
            every { isMaster() } returns false
            every { roles } returns mutableSetOf(Role.BREWER)
        }

    private fun queryService(
        users: UserRepository,
        access: CompetitionAccessService,
        styles: BeerEntryStyleService,
        entries: BeerEntryRepository = mockk(relaxed = true),
    ) = BeerEntryQueryService(
        entries = entries,
        competitionAccess = access,
        users = users,
        entryStyles = styles,
    )
}
