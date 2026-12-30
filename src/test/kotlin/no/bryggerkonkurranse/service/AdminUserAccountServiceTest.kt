package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.spyk
import io.mockk.unmockkStatic
import io.mockk.verify
import io.mockk.verifyOrder
import no.bryggerkonkurranse.entity.LocalAccount
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.AdminUserUpdate
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional
import java.util.UUID

class AdminUserAccountServiceTest {
    @Test
    fun `rejects unsupported roles before updating an account`() {
        val userId = UUID.randomUUID()
        val user = mockk<User>()
        val users = mockk<UserRepository> { every { lockWithRolesAndOrganizationsById(userId) } returns user }
        val accountProfiles = mockk<AccountProfileUpdateService>(relaxed = true)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service(users = users, accountProfiles = accountProfiles).updateUser(
                    userId,
                    AdminUserUpdate(ProfileFields(), setOf(Role.MASTER)),
                    UUID.randomUUID(),
                )
            }

        assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
        verify(exactly = 0) { accountProfiles.updateProfile(any(), any()) }
    }

    @Test
    fun `changes active status only for a judge`() {
        val userId = UUID.randomUUID()
        val user = spyk(User("Judge"))
        user.organizations += mockk<OrganizationMembership> { every { role } returns OrganizationRole.JUDGE }
        val users = mockk<UserRepository> { every { lockWithRolesAndOrganizationsById(userId) } returns user }

        service(users = users).setJudgeActive(userId, false, UUID.randomUUID())

        assertEquals(false, user.judgeActive)
    }

    @Test
    fun `rejects activation updates for a non-judge`() {
        val userId = UUID.randomUUID()
        val user = mockk<User> { every { organizations } returns mutableSetOf() }
        val users = mockk<UserRepository> { every { lockWithRolesAndOrganizationsById(userId) } returns user }

        mockkStatic("no.bryggerkonkurranse.configuration.BackendTextKt")
        try {
            every { no.bryggerkonkurranse.configuration.backendText("backendUserIsNotJudge") } returns "Not a judge"
            val failure =
                assertThrows(ResponseStatusException::class.java) {
                    service(users = users).setJudgeActive(userId, false, UUID.randomUUID())
                }
            assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        } finally {
            unmockkStatic("no.bryggerkonkurranse.configuration.BackendTextKt")
        }
    }

    @Test
    fun `only a master can lock another account`() {
        val actorId = UUID.randomUUID()
        val targetId = UUID.randomUUID()
        val actor = mockk<User> { every { isMaster() } returns false }
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service(users = users).setLocked(targetId, true, actorId)
            }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
        verify(exactly = 0) { users.lockById(targetId) }
    }

    @Test
    fun `a master cannot lock their own account`() {
        val actorId = UUID.randomUUID()
        val actor = mockk<User> { every { isMaster() } returns true }
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service(users = users).setLocked(actorId, true, actorId)
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { users.lockById(actorId) }
    }

    @Test
    fun `deletes local account before deleting its user`() {
        val actorId = UUID.randomUUID()
        val targetId = UUID.randomUUID()
        val target = mockk<User>()
        val account = mockk<LocalAccount>()
        val users = mockk<UserRepository>(relaxed = true) { every { lockWithRolesAndOrganizationsById(targetId) } returns target }
        val accounts =
            mockk<LocalAccountRepository>(relaxed = true) {
                every { findByUserId(targetId) } returns account
            }

        service(accounts, users).delete(targetId, actorId)

        verifyOrder {
            accounts.delete(account)
            accounts.flush()
            users.delete(target)
        }
    }

    @Test
    fun `prevents deleting the current administrator account`() {
        val actorId = UUID.randomUUID()
        val service = service()

        val failure = assertThrows(ResponseStatusException::class.java) { service.delete(actorId, actorId) }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
    }

    private fun service(
        accounts: LocalAccountRepository = mockk(relaxed = true),
        users: UserRepository = mockk(relaxed = true),
        accountProfiles: AccountProfileUpdateService = mockk(relaxed = true),
    ) = AdminUserAccountService(accounts, users, accountProfiles, mockk(relaxed = true))
}
