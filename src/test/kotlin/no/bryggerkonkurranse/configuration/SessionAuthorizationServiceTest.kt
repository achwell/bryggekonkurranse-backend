package no.bryggerkonkurranse.configuration

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.LocalAccount
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.util.credentialDigest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.CredentialsExpiredException
import org.springframework.security.core.Authentication
import org.springframework.security.core.authority.SimpleGrantedAuthority
import java.util.UUID

class SessionAuthorizationServiceTest {
    @Test
    fun `records authorization duration with bounded outcome tags`() {
        val meterRegistry = SimpleMeterRegistry()
        val service = SessionAuthorizationService(mockk(), meterRegistry)

        service.authorize(authentication("anonymous"), OrganizationRole.ADMIN)

        val timer = meterRegistry.get("app.security.authorization").tag("result", "denied").timer()
        assertEquals(1, timer.count())
        assertEquals("ADMIN", timer.id.getTag("required_role"))
    }

    @Test
    fun `denies a principal that is not a session user`() {
        val decision = service().authorize(authentication("anonymous"))

        assertFalse(decision.isGranted)
    }

    @Test
    fun `expires sessions when the account is missing or its password changed`() {
        val userId = UUID.randomUUID()
        val missingService = service { every { findByUserId(userId) } returns null }
        assertThrows(CredentialsExpiredException::class.java) {
            missingService.authorize(authentication(session(userId, credentialDigest("current"))))
        }

        val changedService = service { every { findByUserId(userId) } returns account("new-password", master = false) }
        assertThrows(CredentialsExpiredException::class.java) {
            changedService.authorize(authentication(session(userId, credentialDigest("old-password"))))
        }
    }

    @Test
    fun `grants only the required role from an unlocked organization`() {
        val userId = UUID.randomUUID()
        val account = account("password", master = false, membership(OrganizationRole.ADMIN, locked = false))
        val authorization = service { every { findByUserId(userId) } returns account }
        val authentication = authentication(session(userId, credentialDigest("password")))

        assertTrue(authorization.authorize(authentication, OrganizationRole.ADMIN).isGranted)
        assertFalse(authorization.authorize(authentication, OrganizationRole.JUDGE).isGranted)
        assertFalse(authorization.authorize(authentication, masterOnly = true).isGranted)
    }

    @Test
    fun `masters bypass role checks while users with only locked organizations expire`() {
        val masterId = UUID.randomUUID()
        val masterService = service { every { findByUserId(masterId) } returns account("password", master = true) }
        val masterAuth = authentication(session(masterId, credentialDigest("password")))
        assertTrue(masterService.authorize(masterAuth, masterOnly = true).isGranted)

        val memberId = UUID.randomUUID()
        val lockedService =
            service {
                every { findByUserId(memberId) } returns
                    account("password", master = false, membership(OrganizationRole.ADMIN, locked = true))
            }
        val memberAuth = authentication(session(memberId, credentialDigest("password")))
        assertThrows(CredentialsExpiredException::class.java) { lockedService.authorize(memberAuth) }
    }

    private fun service(stub: LocalAccountRepository.() -> Unit = {}): SessionAuthorizationService {
        val accounts = mockk<LocalAccountRepository>()
        accounts.stub()
        return SessionAuthorizationService(accounts, SimpleMeterRegistry())
    }

    private fun account(
        password: String,
        master: Boolean,
        vararg memberships: OrganizationMembership,
    ): LocalAccount {
        val user =
            mockk<User> {
                every { locked } returns false
                every { isMaster() } returns master
                every { organizations } returns memberships.toMutableSet()
            }
        val account = mockk<LocalAccount>()
        every { account.user } returns user
        every { account.passwordHash } returns password
        return account
    }

    private fun membership(
        role: OrganizationRole,
        locked: Boolean,
    ): OrganizationMembership {
        val organization = mockk<Organization>()
        every { organization.locked } returns locked
        val membership = mockk<OrganizationMembership>()
        every { membership.organization } returns organization
        every { membership.role } returns role
        return membership
    }

    private fun session(
        userId: UUID,
        stamp: String,
    ) = SessionUser(userId, "user@example.test", "password", stamp, listOf(SimpleGrantedAuthority("ROLE_BREWER")))

    private fun authentication(principal: Any): Authentication = mockk { every { this@mockk.principal } returns principal }
}
