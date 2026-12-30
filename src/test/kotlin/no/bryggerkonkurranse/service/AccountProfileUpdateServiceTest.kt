package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class AccountProfileUpdateServiceTest {
    @Test
    fun `profile update normalizes fields and clears reset token when email changes`() {
        val userId = UUID.randomUUID()
        val user =
            mockk<User>(relaxed = true) {
                every { id } returns userId
                every { profile } returns no.bryggerkonkurranse.entity.ProfileFields(email = "old@example.test")
            }
        val account = mockk<no.bryggerkonkurranse.entity.LocalAccount>(relaxed = true)
        val accounts =
            mockk<LocalAccountRepository> {
                every { findByUserId(userId) } returns account
            }
        val users = mockk<UserRepository>(relaxed = true)
        val service = AccountProfileUpdateService(accounts, users)

        service.updateProfile(user, ProfileFields(firstName = "  Ada ", lastName = "Lovelace", email = " ADA@example.test "))

        verify { accounts.findByUserId(userId) }
        verify { account.clearPasswordReset() }
        verify { user.displayName = "Ada Lovelace" }
        verify { users.flush() }
        verify {
            user.profile =
                match { (val firstName, val lastName, val email) ->
                    firstName == "Ada" && lastName == "Lovelace" && email == "ada@example.test"
                }
        }
    }

    @Test
    fun `judge qualifications must be unique and not-certified must stand alone`() {
        val user = mockk<User>(relaxed = true)
        val service = AccountProfileUpdateService(mockk(), mockk())

        val duplicate =
            assertThrows(ResponseStatusException::class.java) {
                service.updateJudgeQualifications(user, listOf(JudgeQualification.BJCP, JudgeQualification.BJCP))
            }
        val mixed =
            assertThrows(ResponseStatusException::class.java) {
                service.updateJudgeQualifications(user, listOf(JudgeQualification.NOT_CERTIFIED, JudgeQualification.BJCP))
            }

        assertEquals(HttpStatus.BAD_REQUEST, duplicate.statusCode)
        assertEquals(HttpStatus.BAD_REQUEST, mixed.statusCode)
    }
}
