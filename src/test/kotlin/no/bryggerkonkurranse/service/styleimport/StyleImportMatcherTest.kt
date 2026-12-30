package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StyleImportMatcherTest {
    @Test
    fun `matches positional imports by normalized names and rejects ambiguous duplicates`() {
        val current = listOf(category(1, "Lager", style("A", "Pilsner")))
        val sourceCategory = category(99, "L a g e r", style("X", "Pilsner"))

        assertTrue(StyleImportMatcher.hasMatchingStyle(current, version(sourceCategory), positionalCodes = true))
        assertFalse(StyleImportMatcher.hasMatchingStyle(current, version(sourceCategory), positionalCodes = false))
        assertFalse(
            StyleImportMatcher.hasMatchingStyle(
                current,
                version(category(99, "L a g e r", style("X", "Pilsner"), style("Y", "Pilsner"))),
                positionalCodes = true,
            ),
        )
    }

    @Test
    fun `maps a seeded appendix category and legacy style code to the imported identity`() {
        val appendix = category(35, "APPENDIX B: LOCAL STYLES", style("M35A", "Local ale"))

        assertEquals("99", StyleImportMatcher.storedCategoryKey(appendix, "35", hasImportSource = true))
        assertEquals(
            "A",
            StyleImportMatcher.storedStyleKey(
                style = style("M35A", "Local ale"),
                categoryNumber = 35,
                hasImportSource = true,
                positionalCodes = false,
                importFileStylesByKey = mapOf("A" to listOf(style("A", "Local ale"))),
                matchingStyleKey = { it.code },
            ),
        )
    }

    private fun style(
        code: String,
        name: String,
    ) = BeerStyleData(code = code, name = name)

    private fun category(
        number: Int,
        name: String,
        vararg styles: BeerStyleData,
    ) = StyleCategoryData(number, name, styles.toList())

    private fun version(category: StyleCategoryData) = StyleVersionWrite("source", listOf(category))
}
