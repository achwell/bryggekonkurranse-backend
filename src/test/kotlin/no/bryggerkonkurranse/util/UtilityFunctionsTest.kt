package no.bryggerkonkurranse.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UtilityFunctionsTest {
    @Test
    fun `normalizes email using root locale and trims whitespace`() {
        assertEquals("brewer@example.com", normalizeEmail("  Brewer@Example.COM  "))
    }

    @Test
    fun `formats judge number with three digits`() {
        assertEquals("007", formatJudgeNumber(7))
        assertEquals("123", formatJudgeNumber(123))
    }

    @Test
    fun `creates stable sha 256 credential digest`() {
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            credentialDigest("hello"),
        )
    }
}
