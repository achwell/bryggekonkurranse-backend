package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class CompetitionServiceTest {
    @Test
    fun `access service allows an organizer in the competition organization`() {
        val actorId = UUID.randomUUID()
        val organization = Organization("Test", "123456789")
        val actor = User("Organizer").also { it.organizations.add(OrganizationMembership(organization, it, OrganizationRole.ORGANIZER)) }
        val competition =
            mockk<Competition> {
                every { this@mockk.organization } returns organization
                every { coOrganizers } returns mutableSetOf()
            }
        val access = accessService(actor, competition)
        assertSame(competition, access.manageableCompetition(UUID.randomUUID(), actorId))
    }

    @Test
    fun `access service permits co-organizers and rejects unrelated users`() {
        val actorId = UUID.randomUUID()
        val actor = User("Co-organizer")
        val competition =
            mockk<Competition> {
                every { organization } returns Organization("Test", "123456789")
                every { coOrganizers } returns mutableSetOf(mockk<User> { every { id } returns actorId })
            }
        assertSame(competition, accessService(actor, competition).manageableCompetition(UUID.randomUUID(), actorId))

        val outsiderId = UUID.randomUUID()
        val outsider = User("Outsider")
        val error =
            assertThrows(ResponseStatusException::class.java) {
                accessService(outsider, competition).manageableCompetition(UUID.randomUUID(), outsiderId)
            }
        assertEquals(HttpStatus.FORBIDDEN, error.statusCode)
    }

    @Test
    fun `status policy disallows reopening registration after deadline`() {
        val id = UUID.randomUUID()
        val competition =
            mockk<Competition> {
                every { this@mockk.id } returns id
                every { status } returns CompetitionStatus.JUDGING
                every { registrationDeadline } returns LocalDate.now(ZoneId.of("Europe/Oslo")).minusDays(1)
            }
        val progress = mockk<JudgingProgressRepository> { every { hasJudgingBeenDone(id) } returns false }
        val policy = CompetitionStatusPolicy(mockk(relaxed = true), progress)
        assertEquals(false, policy.canTransition(competition, CompetitionStatus.REGISTRATION))
    }

    private fun accessService(
        actor: User,
        competition: Competition,
    ): CompetitionAccessService {
        val users =
            mockk<UserRepository> {
                every { lockWithRolesAndOrganizationsById(any()) } returns actor
                every { findWithRolesAndOrganizationsById(any()) } returns actor
            }
        val competitions =
            mockk<CompetitionRepository> {
                every { lockByIdWithOrganization(any()) } returns competition
                every { findWithOrganization(any()) } returns competition
            }
        return CompetitionAccessService(competitions, users, mockk<OrganizationRepository>(relaxed = true))
    }
}
