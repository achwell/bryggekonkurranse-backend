package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class CompetitionAccessServiceTest {
    @Test
    fun `demo users cannot view open competitions outside the demo organization`() {
        val actorId = UUID.fromString("e1000000-0000-4000-8000-000000000001")
        val competitionId = UUID.randomUUID()
        val organization =
            mockk<Organization> {
                every { id } returns UUID.randomUUID()
                every { locked } returns false
            }
        val actor =
            mockk<User> {
                every { id } returns actorId
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf()
            }
        val competition =
            mockk<Competition> {
                every { this@mockk.organization } returns organization
                every { openToAllBrewers } returns true
            }
        val access =
            CompetitionAccessService(
                mockk { every { findDetailsById(competitionId) } returns competition },
                mockk { every { findWithRolesAndOrganizationsById(actorId) } returns actor },
                mockk(),
            )

        val failure = assertThrows(ResponseStatusException::class.java) { access.visibleCompetition(competitionId, actorId) }

        assertEquals(HttpStatus.NOT_FOUND, failure.statusCode)
    }

    @Test
    fun `non demo users cannot view demo competitions even when open to all brewers`() {
        val actorId = UUID.randomUUID()
        val competitionId = UUID.randomUUID()
        val organization =
            mockk<Organization> {
                every { id } returns DemoTenantBoundary.demoOrganizationId
                every { locked } returns false
            }
        val actor =
            mockk<User> {
                every { id } returns actorId
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf()
            }
        val competition =
            mockk<Competition> {
                every { this@mockk.organization } returns organization
                every { openToAllBrewers } returns true
            }
        val access =
            CompetitionAccessService(
                mockk { every { findDetailsById(competitionId) } returns competition },
                mockk { every { findWithRolesAndOrganizationsById(actorId) } returns actor },
                mockk(),
            )

        val failure = assertThrows(ResponseStatusException::class.java) { access.visibleCompetition(competitionId, actorId) }

        assertEquals(HttpStatus.NOT_FOUND, failure.statusCode)
    }

    @Test
    fun `locked organization membership does not grant competition visibility`() {
        val actorId = UUID.randomUUID()
        val competitionId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val membershipOrganization =
            mockk<Organization> {
                every { id } returns organizationId
                every { locked } returns true
            }
        val membership = mockk<OrganizationMembership> { every { organization } returns membershipOrganization }
        val actor =
            mockk<User> {
                every { id } returns actorId
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf(membership)
            }
        val competitionOrganization =
            mockk<Organization> {
                every { id } returns organizationId
                every { locked } returns false
            }
        val competition =
            mockk<Competition> {
                every { organization } returns competitionOrganization
                every { openToAllBrewers } returns false
            }
        val users = mockk<UserRepository> { every { findWithRolesAndOrganizationsById(actorId) } returns actor }
        val competitions = mockk<CompetitionRepository> { every { findDetailsById(competitionId) } returns competition }
        val access = CompetitionAccessService(competitions, users, mockk<OrganizationRepository>())

        val failure = assertThrows(ResponseStatusException::class.java) { access.visibleCompetition(competitionId, actorId) }

        assertEquals(HttpStatus.NOT_FOUND, failure.statusCode)
    }
}
