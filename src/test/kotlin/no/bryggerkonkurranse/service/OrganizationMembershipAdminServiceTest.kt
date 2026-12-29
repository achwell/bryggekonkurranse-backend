package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationMembershipWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.OrganizationMembershipRepository
import no.bryggerkonkurranse.repository.OrganizationMembershipRow
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional
import java.util.UUID

class OrganizationMembershipAdminServiceTest {
    @Test
    fun `does not assign a demo fixture user to another organization`() {
        val organizationId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val userId = UUID.fromString("e1000000-0000-4000-8000-000000000001")
        val actor = mockk<User> { every { isMaster() } returns true }
        val fixtureUser =
            mockk<User> {
                every { id } returns userId
                every { organizations } returns mutableSetOf()
            }
        val users =
            mockk<UserRepository> {
                every { findById(actorId) } returns Optional.of(actor)
                every { lockById(userId) } returns fixtureUser
            }
        val organizations =
            mockk<OrganizationRepository> {
                every { findById(organizationId) } returns Optional.of(organization(organizationId))
            }
        val service = OrganizationMembershipAdminService(users, organizations, mockk())

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.setMembership(organizationId, OrganizationMembershipWrite(userId, setOf(OrganizationRole.ADMIN)), actorId)
            }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
        assertEquals(emptySet<OrganizationMembership>(), fixtureUser.organizations)
    }

    @Test
    fun `demo admins cannot manage memberships in another organization`() {
        val organizationId = UUID.randomUUID()
        val actorId = UUID.fromString("e1000000-0000-4000-8000-000000000017")
        val actor =
            mockk<User> {
                every { id } returns actorId
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf()
            }
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }
        val organizations =
            mockk<OrganizationRepository> {
                every { findById(organizationId) } returns Optional.of(organization(organizationId))
            }
        val service = OrganizationMembershipAdminService(users, organizations, mockk())

        val failure = assertThrows(ResponseStatusException::class.java) { service.memberships(organizationId, actorId) }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    @Test
    fun `replaces organization roles for a member`() {
        val organizationId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val organization = organization(organizationId)
        val actor =
            mockk<User> {
                every { isMaster() } returns true
            }
        val oldOrganization = organization(organizationId)
        val user = mockk<User>(relaxed = true)
        val memberships = mutableSetOf(OrganizationMembership(oldOrganization, user, OrganizationRole.JUDGE))
        every { user.organizations } returns memberships
        val users =
            mockk<UserRepository> {
                every { findById(actorId) } returns Optional.of(actor)
                every { lockById(userId) } returns user
            }
        val organizations =
            mockk<OrganizationRepository> {
                every { findById(organizationId) } returns Optional.of(organization)
            }
        val service = OrganizationMembershipAdminService(users, organizations, mockk())

        service.setMembership(
            organizationId,
            OrganizationMembershipWrite(userId, setOf(OrganizationRole.ADMIN)),
            actorId,
        )

        assertEquals(setOf(OrganizationRole.ADMIN), memberships.mapNotNull { it.role }.toSet())
        assertEquals(1, memberships.size)
        assertEquals(organizationId, memberships.single().organization.id)
    }

    @Test
    fun `denies membership changes by a non administrator`() {
        val organizationId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val actor =
            mockk<User> {
                every { id } returns actorId
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf()
            }
        val users =
            mockk<UserRepository> {
                every { findById(actorId) } returns Optional.of(actor)
            }
        val organizations =
            mockk<OrganizationRepository> {
                every { findById(organizationId) } returns Optional.of(organization(organizationId))
            }
        val service = OrganizationMembershipAdminService(users, organizations, mockk())

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.setMembership(
                    organizationId,
                    OrganizationMembershipWrite(UUID.randomUUID(), setOf(OrganizationRole.JUDGE)),
                    actorId,
                )
            }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
        verify(exactly = 0) { users.lockById(any()) }
    }

    @Test
    fun `lists only membership rows returned for the requested organization`() {
        val organizationId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val actor = mockk<User> { every { isMaster() } returns true }
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }
        val organizations =
            mockk<OrganizationRepository> {
                every { findById(organizationId) } returns Optional.of(organization(organizationId))
            }
        val adminRow =
            mockk<OrganizationMembershipRow> {
                every { this@mockk.userId } returns userId
                every { role } returns OrganizationRole.ADMIN
            }
        val judgeRow =
            mockk<OrganizationMembershipRow> {
                every { this@mockk.userId } returns userId
                every { role } returns OrganizationRole.JUDGE
            }
        val membershipRows =
            mockk<OrganizationMembershipRepository> {
                every { findRowsByOrganizationId(organizationId) } returns listOf(adminRow, judgeRow)
            }
        val service = OrganizationMembershipAdminService(users, organizations, membershipRows)

        assertEquals(
            listOf(OrganizationMembershipWrite(userId, setOf(OrganizationRole.ADMIN, OrganizationRole.JUDGE))),
            service.memberships(organizationId, actorId),
        )
        verify(exactly = 0) { users.findAll() }
        verify { membershipRows.findRowsByOrganizationId(organizationId) }
    }

    private fun organization(id: UUID) =
        mockk<Organization> {
            every { this@mockk.id } returns id
            every { locked } returns false
        }
}
