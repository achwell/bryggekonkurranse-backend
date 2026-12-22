package no.bryggerkonkurranse.service.styleimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BjcpStyleBlockParserTest {
    @Test
    fun `parses profile sections notes and vital ranges`() {
        val style =
            BjcpStyleBlockParser.parse(
                "A",
                "Test lager",
                listOf(
                    "Overall Impression:", "Clean and balanced.",
                    "Aroma:", "Fresh malt.",
                    "Appearance:", "Pale gold.",
                    "Flavor:", "Dry finish.",
                    "Mouthfeel:", "Light body.",
                    "Commercial Examples:", "Example lager.",
                    "Vital Statistics", "OG: 1.044 - 1.050", "FG: 1.008 - 1.012",
                    "ABV: 4.5 - 5.3%", "IBUs: 18 - 25", "SRM: 6 - 12",
                ),
            )

        assertEquals("A", style.code)
        assertEquals("Test lager", style.name)
        assertTrue(style.notes?.startsWith("Overall Impression: Clean and balanced.") == true)
        assertEquals("Fresh malt.", style.profile?.aroma)
        assertEquals("Pale gold.", style.profile?.look)
        assertEquals("Dry finish.", style.profile?.flavor)
        assertEquals("Light body.", style.profile?.mouthfeel)
        assertEquals("Example lager.", style.profile?.examples)
        assertEquals(1044.0, style.vitals?.ogMin)
        assertEquals(1050.0, style.vitals?.ogMax)
        assertEquals(1008.0, style.vitals?.fgMin)
        assertEquals(1012.0, style.vitals?.fgMax)
        assertEquals(4.5, style.vitals?.abvMin)
        assertEquals(5.3, style.vitals?.abvMax)
        assertEquals(18.0, style.vitals?.ibuMin)
        assertEquals(25.0, style.vitals?.ibuMax)
        assertEquals(11.82, style.vitals?.ebcMin)
        assertEquals(23.64, style.vitals?.ebcMax)
    }

    @Test
    fun `rejects a style block without recognized sections`() {
        assertThrows(IllegalArgumentException::class.java) {
            BjcpStyleBlockParser.parse("A", "Test lager", listOf("No headings here"))
        }
    }
}
