package no.bryggerkonkurranse.service

import org.hibernate.exception.ConstraintViolationException
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import java.sql.SQLException

class AccountRegistrationServiceTest {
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
