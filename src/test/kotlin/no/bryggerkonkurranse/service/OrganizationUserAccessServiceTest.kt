package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional
import java.util.UUID

class OrganizationUserAccessServiceTest {
    @Test
    fun `administrator scope contains only unlocked organizations they administer`() {
        val managedId = UUID.randomUUID()
        val judgeOnlyId = UUID.randomUUID()
        val lockedAdminId = UUID.randomUUID()
        val actor =
            user(
                false,
                membership(managedId, OrganizationRole.ADMIN),
                membership(judgeOnlyId, OrganizationRole.JUDGE),
                membership(lockedAdminId, OrganizationRole.ADMIN, locked = true),
            )
        val service = OrganizationUserAccessService(mockk { every { findWithRolesAndOrganizationsById(any()) } returns actor })

        assertEquals(setOf(managedId), service.scopeFor(UUID.randomUUID()).organizationIds)
    }

    @Test
    fun `administrator cannot manage a user belonging to another organization`() {
        val managedId = UUID.randomUUID()
        val foreignId = UUID.randomUUID()
        val actor = user(false, membership(managedId, OrganizationRole.ADMIN))
        val target = user(false, membership(foreignId, OrganizationRole.JUDGE))
        val service = service(actor)

        val failure = assertThrows(ResponseStatusException::class.java) { service.requireManagedUser(UUID.randomUUID(), target) }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    @Test
    fun `administrator cannot edit a user shared with an organization outside their scope`() {
        val managedId = UUID.randomUUID()
        val foreignId = UUID.randomUUID()
        val actor = user(false, membership(managedId, OrganizationRole.ADMIN))
        val target = user(false, membership(managedId, OrganizationRole.JUDGE), membership(foreignId, OrganizationRole.JUDGE))

        val failure = assertThrows(ResponseStatusException::class.java) { service(actor).requireManagedUser(UUID.randomUUID(), target) }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    @Test
    fun `administrator cannot manage a master account`() {
        val managedId = UUID.randomUUID()
        val actor = user(false, membership(managedId, OrganizationRole.ADMIN))
        val target = user(true, membership(managedId, OrganizationRole.ADMIN))

        val failure = assertThrows(ResponseStatusException::class.java) { service(actor).requireManagedUser(UUID.randomUUID(), target) }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    @Test
    fun `demo administrator cannot manage a non-demo user`() {
        val actor = user(false, membership(DemoTenantBoundary.demoOrganizationId, OrganizationRole.ADMIN))
        val target = user(false, membership(UUID.randomUUID(), OrganizationRole.JUDGE))

        val failure = assertThrows(ResponseStatusException::class.java) { service(actor).requireManagedUser(UUID.randomUUID(), target) }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    private fun service(actor: User) =
        OrganizationUserAccessService(
            mockk<UserRepository> { every { findWithRolesAndOrganizationsById(any()) } returns actor },
        )

    private fun user(
        master: Boolean,
        vararg memberships: OrganizationMembership,
    ): User =
        mockk {
            every { isMaster() } returns master
            every { organizations } returns memberships.toMutableSet()
            every { id } returns null
        }

    private fun membership(
        organizationId: UUID,
        role: OrganizationRole,
        locked: Boolean = false,
    ): OrganizationMembership {
        val organization =
            mockk<Organization> {
                every { id } returns organizationId
                every { this@mockk.locked } returns locked
            }
        return mockk {
            every { this@mockk.organization } returns organization
            every { this@mockk.role } returns role
        }
    }
}
