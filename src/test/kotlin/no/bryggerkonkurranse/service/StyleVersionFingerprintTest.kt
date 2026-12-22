package no.bryggerkonkurranse.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tools.jackson.databind.ObjectMapper

class StyleVersionFingerprintTest {
    private val fingerprint = StyleVersionFingerprint(ObjectMapper())

    @Test
    fun `creates stable hashes and quoted entity tags from serialized values`() {
        val value = mapOf("label" to "2026", "categories" to listOf("Lager", "Ale"))

        val digest = fingerprint.digest(value)

        assertEquals(digest, fingerprint.digest(value))
        assertNotEquals(digest, fingerprint.digest(value + ("label" to "2027")))
        assertTrue(digest.matches(Regex("[0-9a-f]{64}")))
        assertEquals("\"$digest\"", fingerprint.entityTag(value))
    }
}
