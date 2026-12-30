package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.entity.LocalAccount
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.LocalAccountRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class AuthenticatedUserServiceTest {
    @Test
    fun `resolves user through a valid session principal`() {
        val userId = UUID.randomUUID()
        val user = mockk<User>()
        val account = mockk<LocalAccount>()
        every { account.user } returns user
        val accounts = mockk<LocalAccountRepository> { every { findByUserId(userId) } returns account }
        val authentication = authentication(mockk<SessionUser> { every { this@mockk.userId } returns userId })

        assertEquals(user, AuthenticatedUserService(accounts).requireUser(authentication))
    }

    @Test
    fun `rejects a non-session principal or missing account`() {
        val service = AuthenticatedUserService(mockk<LocalAccountRepository> { every { findByUserId(any()) } returns null })

        val noSession = assertThrows(ResponseStatusException::class.java) { service.requireUser(authentication("anonymous")) }
        assertEquals(HttpStatus.UNAUTHORIZED, noSession.statusCode)

        val missingAccount =
            assertThrows(ResponseStatusException::class.java) {
                service.requireUser(authentication(mockk<SessionUser> { every { userId } returns UUID.randomUUID() }))
            }
        assertEquals(HttpStatus.UNAUTHORIZED, missingAccount.statusCode)
    }

    private fun authentication(principal: Any): Authentication = mockk { every { this@mockk.principal } returns principal }
}
