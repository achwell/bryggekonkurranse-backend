package no.bryggerkonkurranse.configuration

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.LocalAccount
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.util.credentialDigest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.DisabledException
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UsernameNotFoundException
import java.util.UUID

class LocalAccountUserDetailsServiceTest {
    @Test
    fun `normalizes email and builds a session principal for an available account`() {
        val userId = UUID.randomUUID()
        val user =
            mockk<User> {
                every { id } returns userId
                every { locked } returns false
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf()
                every { roleAuthorities() } returns listOf(SimpleGrantedAuthority("ROLE_BREWER"))
            }
        val account = mockk<LocalAccount>()
        every { account.user } returns user
        every { account.passwordHash } returns "encoded-password"
        val accounts = mockk<LocalAccountRepository> { every { findByEmail("person@example.test") } returns account }

        val principal = LocalAccountUserDetailsService(accounts).loadUserByUsername(" Person@Example.Test ") as SessionUser

        assertEquals(userId, principal.userId)
        assertEquals("person@example.test", principal.username)
        assertEquals("encoded-password", principal.password)
        assertEquals("ROLE_BREWER", principal.authorities.single().authority)
        assertEquals(credentialDigest("encoded-password"), principal.credentialStamp)
        verify { accounts.findByEmail("person@example.test") }
    }

    @Test
    fun `rejects missing and locked accounts`() {
        val missing = LocalAccountUserDetailsService(mockk<LocalAccountRepository> { every { findByEmail(any()) } returns null })
        assertThrows(UsernameNotFoundException::class.java) { missing.loadUserByUsername("missing@example.test") }

        val lockedUser = mockk<User> { every { locked } returns true }
        val lockedAccount =
            mockk<LocalAccount> {
                every { user } returns lockedUser
                every { passwordHash } returns "hash"
            }
        val locked = LocalAccountUserDetailsService(mockk { every { findByEmail(any()) } returns lockedAccount })
        assertThrows(DisabledException::class.java) { locked.loadUserByUsername("locked@example.test") }
    }

    @Test
    fun `recognizes masters through locked organizations`() {
        val userId = UUID.randomUUID()
        val user =
            mockk<User> {
                every { id } returns userId
                every { locked } returns false
                every { isMaster() } returns true
                every { organizations } returns mutableSetOf(mockk { every { organization.locked } returns true })
                every { roleAuthorities() } returns listOf(SimpleGrantedAuthority("ROLE_MASTER"))
            }
        val account = mockk<LocalAccount>()
        every { account.user } returns user
        every { account.passwordHash } returns "hash"
        val service = LocalAccountUserDetailsService(mockk { every { findByEmail(any()) } returns account })

        assertEquals(userId, (service.loadUserByUsername("master@example.test") as SessionUser).userId)
    }
}
