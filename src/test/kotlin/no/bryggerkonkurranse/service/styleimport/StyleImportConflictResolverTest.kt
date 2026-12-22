package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StyleImportConflictResolverTest {
    @Test
    fun `combines independent range edits without recording a conflict`() {
        val conflicts = mutableListOf<StyleImportConflict>()
        val resolver = StyleImportConflictResolver(BeerStyleData("A", "Lager"), 1, conflicts, emptyMap())

        val merged = resolver.range("abv", 4.0 to 6.0, 4.0 to 6.0, 5.0 to 6.0, 4.0 to 7.0)

        assertEquals(5.0 to 7.0, merged)
        assertEquals(emptyList<StyleImportConflict>(), conflicts)
    }

    @Test
    fun `records range conflicts and applies the local choice`() {
        val conflicts = mutableListOf<StyleImportConflict>()
        val resolver =
            StyleImportConflictResolver(
                style = BeerStyleData("A", "Lager"),
                category = 1,
                conflicts = conflicts,
                choices = mapOf("1:A:abv" to StyleImportChoice.LOCAL),
            )

        val merged = resolver.range("abv", 4.0 to 6.0, 4.0 to 6.0, 4.0 to 6.5, 4.0 to 7.0)

        assertEquals(4.0 to 6.5, merged)
        assertEquals("1:A:abv", conflicts.single().key)
        assertEquals("4.0 – 6.0", conflicts.single().source)
        assertEquals("4.0 – 6.5", conflicts.single().local)
        assertEquals("4.0 – 7.0", conflicts.single().incoming)
    }
}
