package no.bryggerkonkurranse.service.styleimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BrewersAssociationStyleParserTest {
    @Test
    fun `extracts profile sections and retains style description`() {
        (val code, val notes, val profile) =
            BrewersAssociationStyleParser.parse(
                code = "S01",
                name = "Test Lager",
                lines =
                    listOf(
                        "Color: Pale gold",
                        "Clarity: Clear",
                        "Perceived Malt Aroma & Flavor: Fresh bread",
                        "Perceived Hop Aroma & Flavor: Light citrus",
                        "Body: Medium",
                    ),
            )

        assertEquals("S01", code)
        assertEquals("Pale gold", profile?.look?.substringAfter("Color: ")?.substringBefore("\n"))
        assertTrue(profile?.aroma?.contains("Fresh bread") == true)
        assertTrue(notes?.contains("Light citrus") == true)
    }
}
