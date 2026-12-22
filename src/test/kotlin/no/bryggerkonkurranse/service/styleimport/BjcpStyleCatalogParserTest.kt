package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeverageType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BjcpStyleCatalogParserTest {
    @Test
    fun `parses ordered beverage categories and their style blocks`() {
        val result =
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

        assertEquals("2025", result.label)
        assertEquals(listOf(1, 2), result.categories.map { it.number })
        assertEquals(listOf("A", "A"), result.categories.map { it.styles.single().code })
        assertEquals("Clear and bright.", result.categories.first().styles.single().profile?.look)
        assertEquals("Pale gold.", result.categories.last().styles.single().profile?.look)
    }
}
