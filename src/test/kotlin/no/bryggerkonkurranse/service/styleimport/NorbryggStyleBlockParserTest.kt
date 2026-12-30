package no.bryggerkonkurranse.service.styleimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NorbryggStyleBlockParserTest {
    @Test
    fun `parses update metadata vital data and profile sections from a style block`() {
        (val code, val updated, val updatedNotes, val notes, val vitals, val profile) =
            NorbryggStyleBlockParser.parse(
                code = "A",
                name = "Testlager",
                lines =
                    listOf(
                        "Stilnotat.",
                        "Oppdatert: 2026-12-07. Språkvask.",
                        "OG FG Alk. % IBU EBC",
                        "1044–1050 1008–1012 4,5–5,3 18–25 6–12",
                        "Aroma",
                        "Lyst malt.",
                        "Smak",
                        "Tørr og ren.",
                    ),
            )

        assertEquals("A", code)
        assertEquals("2026-12-07", updated.toString())
        assertEquals("Språkvask.", updatedNotes)
        assertEquals("Stilnotat.", notes)
        assertEquals(1044.0, vitals?.ogMin)
        assertEquals(1050.0, vitals?.ogMax)
        assertEquals("Lyst malt.", profile?.aroma)
        assertEquals("Tørr og ren.", profile?.flavor)
    }

    @Test
    fun `identifies update markers without matching ordinary description lines`() {
        assertTrue(NorbryggStyleBlockParser.isUpdate("Oppdatert: 2026-12-07."))
        assertFalse(NorbryggStyleBlockParser.isUpdate("Oppdatert i 2026"))
    }
}
