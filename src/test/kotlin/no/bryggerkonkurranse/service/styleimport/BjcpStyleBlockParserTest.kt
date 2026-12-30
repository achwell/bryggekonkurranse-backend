package no.bryggerkonkurranse.service.styleimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BjcpStyleBlockParserTest {
    @Test
    fun `parses profile sections notes and vital ranges`() {
        (val code, val name, val notes, val vitals, val profile) =
            BjcpStyleBlockParser.parse(
                "A",
                "Test lager",
                listOf(
                    "Overall Impression:",
                    "Clean and balanced.",
                    "Aroma:",
                    "Fresh malt.",
                    "Appearance:",
                    "Pale gold.",
                    "Flavor:",
                    "Dry finish.",
                    "Mouthfeel:",
                    "Light body.",
                    "Commercial Examples:",
                    "Example lager.",
                    "Vital Statistics",
                    "OG: 1.044 - 1.050",
                    "FG: 1.008 - 1.012",
                    "ABV: 4.5 - 5.3%",
                    "IBUs: 18 - 25",
                    "SRM: 6 - 12",
                ),
            )

        assertEquals("A", code)
        assertEquals("Test lager", name)
        assertTrue(notes?.startsWith("Overall Impression: Clean and balanced.") == true)
        assertEquals("Fresh malt.", profile?.aroma)
        assertEquals("Pale gold.", profile?.look)
        assertEquals("Dry finish.", profile?.flavor)
        assertEquals("Light body.", profile?.mouthfeel)
        assertEquals("Example lager.", profile?.examples)
        assertEquals(1044.0, vitals?.ogMin)
        assertEquals(1050.0, vitals?.ogMax)
        assertEquals(1008.0, vitals?.fgMin)
        assertEquals(1012.0, vitals?.fgMax)
        assertEquals(4.5, vitals?.abvMin)
        assertEquals(5.3, vitals?.abvMax)
        assertEquals(18.0, vitals?.ibuMin)
        assertEquals(25.0, vitals?.ibuMax)
        assertEquals(11.82, vitals?.ebcMin)
        assertEquals(23.64, vitals?.ebcMax)
    }

    @Test
    fun `rejects a style block without recognized sections`() {
        assertThrows(IllegalArgumentException::class.java) {
            BjcpStyleBlockParser.parse("A", "Test lager", listOf("No headings here"))
        }
    }
}
