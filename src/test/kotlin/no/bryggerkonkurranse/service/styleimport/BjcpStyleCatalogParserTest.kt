package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeverageType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BjcpStyleCatalogParserTest {
    @Test
    fun `parses ordered beverage categories and their style blocks`() {
        (val label, val categories) =
            BjcpStyleCatalogParser.parse(
                text =
                    """
                    C1. FIRST CATEGORY
                    C1A. First cider
                    Appearance
                    Clear and bright.
                    C2. SECOND CATEGORY
                    C2A. Second cider
                    Appearance
                    Pale gold.
                    """.trimIndent(),
                beverage = BeverageType.CIDER,
                edition = "2025",
            )

        assertEquals("2025", label)
        assertEquals(listOf(1, 2), categories.map { it.number })
        assertEquals(listOf("A", "A"), categories.map { it.styles.single().code })
        assertEquals(
            "Clear and bright.",
            categories
                .first()
                .styles
                .single()
                .profile
                ?.look,
        )
        assertEquals(
            "Pale gold.",
            categories
                .last()
                .styles
                .single()
                .profile
                ?.look,
        )
    }
}
