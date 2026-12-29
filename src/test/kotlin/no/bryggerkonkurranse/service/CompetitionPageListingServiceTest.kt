package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional
import java.util.UUID

class CompetitionPageListingServiceTest {
    @Test
    fun `rejects organization filters outside the current user's memberships`() {
        val actorId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val actor =
            mockk<User> {
                every { id } returns actorId
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf()
            }
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }
        val competitions = mockk<CompetitionRepository>(relaxed = true)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service(users, competitions).listPage(actorId, organizationId, ListPageQuery(), archived = null)
            }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
        verify(exactly = 0) {
            competitions.findVisiblePageIds(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())
        }
    }

    @Test
    fun `requires an existing user before listing competitions`() {
        val users = mockk<UserRepository> { every { findById(any()) } returns Optional.empty() }

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service(users).listPage(UUID.randomUUID(), null, ListPageQuery(), archived = false)
            }

        assertEquals(HttpStatus.UNAUTHORIZED, failure.statusCode)
    }

    private fun service(
        users: UserRepository = mockk(relaxed = true),
        competitions: CompetitionRepository = mockk(relaxed = true),
    ) = CompetitionPageListingService(
        competitions,
        mockk<BeerEntryRepository>(relaxed = true),
        users,
        mockk<JudgingProgressRepository>(relaxed = true),
        mockk<StyleGuidelineSettingsRepository>(relaxed = true),
    )
}
