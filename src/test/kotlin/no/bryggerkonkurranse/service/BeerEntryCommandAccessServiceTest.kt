package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class BeerEntryCommandAccessServiceTest {
    private val users = mockk<UserRepository>()
    private val competitions = mockk<CompetitionRepository>()
    private val registrationPolicy = mockk<BeerEntryRegistrationPolicy>()
    private val service = BeerEntryCommandAccessService(users, competitions, registrationPolicy)

    @Test
    fun `returns locked brewer and competition after registration checks`() {
        val brewerId = UUID.randomUUID()
        val competitionId = UUID.randomUUID()
        val brewer = brewer()
        val competition = mockk<Competition>()
        every { users.lockById(brewerId) } returns brewer
        every { competitions.lockById(competitionId) } returns competition
        every { registrationPolicy.requireRegistrationOpen(competition) } returns Unit

        (val brewer1 = brewer, val competition1 = competition) = service.requireWritableContext(competitionId, brewerId)

        assertSame(brewer, brewer1)
        assertSame(competition, competition1)
        verify(exactly = 1) { registrationPolicy.requireRegistrationOpen(competition) }
    }

    @Test
    fun `rejects unauthorized user before locking competition`() {
        val brewerId = UUID.randomUUID()
        val competitionId = UUID.randomUUID()
        val user = mockk<User>()
        every { users.lockById(brewerId) } returns user
        every { user.isMaster() } returns false
        every { user.roles } returns mutableSetOf()

        val error = assertThrows(ResponseStatusException::class.java) {
            service.requireWritableContext(competitionId, brewerId)
        }

        assertEquals(HttpStatus.FORBIDDEN, error.statusCode)
        verify(exactly = 0) { competitions.lockById(any()) }
    }

    @Test
    fun `returns not found when competition is missing`() {
        val brewerId = UUID.randomUUID()
        val competitionId = UUID.randomUUID()
        every { users.lockById(brewerId) } returns brewer()
        every { competitions.lockById(competitionId) } returns null

        val error = assertThrows(ResponseStatusException::class.java) {
            service.requireWritableContext(competitionId, brewerId)
        }

        assertEquals(HttpStatus.NOT_FOUND, error.statusCode)
        verify(exactly = 0) { registrationPolicy.requireRegistrationOpen(any()) }
    }

    @Test
    fun `propagates registration policy rejection`() {
        val brewerId = UUID.randomUUID()
        val competitionId = UUID.randomUUID()
        val competition = mockk<Competition>()
        every { users.lockById(brewerId) } returns brewer()
        every { competitions.lockById(competitionId) } returns competition
        every { registrationPolicy.requireRegistrationOpen(competition) } throws ResponseStatusException(HttpStatus.CONFLICT)

        val error = assertThrows(ResponseStatusException::class.java) {
            service.requireWritableContext(competitionId, brewerId)
        }

        assertEquals(HttpStatus.CONFLICT, error.statusCode)
    }

    private fun brewer() = mockk<User>().also { user ->
        every { user.isMaster() } returns false
        every { user.roles } returns mutableSetOf(Role.BREWER)
    }
}
