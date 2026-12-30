package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.hibernate.exception.ConstraintViolationException
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import java.sql.SQLException

class AccountRegistrationServiceTest {
    @Test
    fun `registration saves judge interest without granting organization access`() {
        val accounts = mockk<LocalAccountRepository>(relaxed = true)
        val users = mockk<UserRepository>(relaxed = true)
        val passwords = mockk<PasswordEncoder> { every { encode("secret-password") } returns "hash" }
        val jdbc = mockk<JdbcTemplate> { every { update(any<String>()) } returns 0 }
        val organizations = mockk<OrganizationRepository>(relaxed = true)
        every { accounts.saveAndFlush(any()) } answers { firstArg() }
        val service = AccountRegistrationService(accounts, users, passwords, jdbc, organizations)

        val user =
            service.create(
                Registration(
                    password = "secret-password",
                    profile =
                        ProfileFields(
                            firstName = "Ada",
                            lastName = "Lovelace",
                            judgeQualifications = listOf(JudgeQualification.BJCP),
                        ),
                ),
            )

        assertTrue(user.judgeQualifications.contains(JudgeQualification.BJCP))
        assertTrue(user.organizations.isEmpty())
        assertTrue(user.roles == mutableSetOf(Role.BREWER))
    }

    @Test
    fun `email unique constraint maps to conflict`() {
        val failure =
            DataIntegrityViolationException(
                "duplicate",
                ConstraintViolationException("duplicate", SQLException("duplicate"), "uq_app_users_email"),
            )

        val mapped = emailConflictFor(failure)

        assertSame(HttpStatus.CONFLICT, checkNotNull(mapped).statusCode)
    }

    @Test
    fun `H2 email constraint detail maps to conflict`() {
        val h2Constraint = "PUBLIC.UQ_APP_USERS_EMAIL INDEX PUBLIC.UQ_APP_USERS_EMAIL_INDEX_4"
        val failure =
            DataIntegrityViolationException(
                "duplicate",
                ConstraintViolationException("duplicate", SQLException("duplicate"), h2Constraint),
            )

        val mapped = emailConflictFor(failure)

        assertSame(HttpStatus.CONFLICT, checkNotNull(mapped).statusCode)
    }

    @Test
    fun `other integrity violation is rethrown`() {
        val failure = DataIntegrityViolationException("other constraint", SQLException("Unique key APP_USERS(DISPLAY_NAME)"))

        val mapped = emailConflictFor(failure)

        assertSame(null, mapped)
        assertTrue(failure.message!!.contains("other constraint"))
    }
}
