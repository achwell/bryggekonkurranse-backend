package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StyleThreeWayMergeTest {
    @Test
    fun `records a conflict and applies the selected local value`() {
        val original = BeerStyleData(code = "A", name = "Lager", notes = "Original")
        val local = original.copy(notes = "Local edit")
        val incoming = original.copy(notes = "New import")
        val conflicts = mutableListOf<StyleImportConflict>()

        val merged =
            StyleThreeWayMerge(
                incoming = incoming,
                previous = local,
                original = original,
                originalImport = original,
                category = 1,
                conflicts = conflicts,
                choices = mapOf("1:A:notes" to StyleImportChoice.LOCAL),
            ).merge()

        assertEquals("Local edit", merged.notes)
        assertEquals(listOf("1:A:notes"), conflicts.map { it.key })
    }
}
