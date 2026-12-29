package no.bryggerkonkurranse.configuration

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder

class PasswordEncoderTest {
    @Test
    fun `uses versioned PBKDF2 hashes and upgrades legacy hashes after a match`() {
        val registry = SimpleMeterRegistry()
        val encoder = SecurityConfiguration(mockk()).passwordEncoder(registry)
        val rawPassword = "sufficiently-long-test-password"
        val legacyHash = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(rawPassword)

        assertTrue(encoder.matches(rawPassword, legacyHash))
        assertTrue(encoder.upgradeEncoding(legacyHash))
        val upgradedHash = checkNotNull(encoder.encode(rawPassword))
        assertTrue(upgradedHash.startsWith("{pbkdf2@SpringSecurity_v5_8}"))
        assertTrue(encoder.matches(rawPassword, upgradedHash))
        assertFalse(encoder.upgradeEncoding(upgradedHash))
        assertTrue(
            registry
                .get("app.security.password_hash")
                .tag("operation", "matches")
                .timer()
                .count() == 2L,
        )
        assertTrue(
            registry
                .get("app.security.password_hash")
                .tag("operation", "encode")
                .timer()
                .count() == 1L,
        )
    }
}
