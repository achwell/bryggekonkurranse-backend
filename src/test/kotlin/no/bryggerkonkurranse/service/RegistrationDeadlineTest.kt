package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.util.requireOpenRegistration

import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class RegistrationDeadlineTest {
    private val oslo = ZoneId.of("Europe/Oslo")
    private val deadline = LocalDate.of(2026, 12, 7)

    @Test
    fun `registration remains open through deadline date and closes the next day`() {
        val deadlineDay = Clock.fixed(Instant.parse("2026-12-07T22:59:59Z"), oslo)
        assertDoesNotThrow { requireOpenRegistration(deadline, deadlineDay) }

        val followingDay = Clock.fixed(Instant.parse("2026-12-07T23:00:00Z"), oslo)
        val failure =
            assertThrows(ResponseStatusException::class.java) {
                requireOpenRegistration(deadline, followingDay)
            }
        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
    }
}
