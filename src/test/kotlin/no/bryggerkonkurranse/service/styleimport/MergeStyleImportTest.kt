package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleEntryField
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class MergeStyleImportTest {
    private val original =
        BeerStyleData(
            code = "A",
            name = "Lager",
            notes = "Kilden",
            profile = StyleProfileData(aroma = "Lys malt", flavor = "Mild"),
            vitals = StyleVitalsData(ogMin = 1040.0, ogMax = 1050.0),
        )

    @Test
    fun `merges independent changes and ignores formatting differences`() {
        val manual =
            original.copy(
                notes = "Manuell beskrivelse",
                profile = StyleProfileData(aroma = "  Lys\nmalt ", flavor = "Mild"),
                vitals = StyleVitalsData(ogMin = 1042.0, ogMax = 1050.0),
            )
        val fresh =
            original.copy(
                profile = StyleProfileData(aroma = "Tydelig humle", flavor = "Mild"),
                vitals = StyleVitalsData(ogMin = 1040.0, ogMax = 1055.0),
            )
        val result = merge(fresh, manual)
        assertTrue(result.conflicts.isEmpty())
        with(result.style()) {
            assertEquals("Manuell beskrivelse", notes)
            assertEquals("Tydelig humle", profile?.aroma)
            assertEquals(StyleVitalsData(ogMin = 1042.0, ogMax = 1055.0), vitals)
        }
    }

    @Test
    fun `resolves fields independently and keeps ranges coherent`() {
        val manual = original.copy(notes = null, vitals = StyleVitalsData(ogMin = 1048.0, ogMax = 1050.0))
        val fresh = original.copy(notes = "Ny kilde", vitals = StyleVitalsData(ogMin = 1040.0, ogMax = 1045.0))
        val review = merge(fresh, manual)
        assertEquals(setOf("1:A:notes", "1:A:og"), review.conflicts.map { it.key }.toSet())
        val resolved = merge(fresh, manual, mapOf("1:A:notes" to StyleImportChoice.LOCAL, "1:A:og" to StyleImportChoice.IMPORT))
        assertEquals(review.conflicts, resolved.conflicts)
        assertEquals(null, resolved.style().notes)
        assertEquals(fresh.vitals, resolved.style().vitals)
    }

    @Test
    fun `reports profile conflicts by field and honors the local choice`() {
        val local = original.copy(profile = StyleProfileData(aroma = "Lokal aroma", flavor = "Mild"))
        val fresh = original.copy(profile = StyleProfileData(aroma = "Ny aroma", flavor = "Mild"))

        val unresolved = merge(fresh, local)
        val resolved = merge(fresh, local, mapOf("1:A:aroma" to StyleImportChoice.LOCAL))

        assertEquals("1:A:aroma", unresolved.conflicts.single().key)
        assertEquals("Lokal aroma", unresolved.conflicts.single().local)
        assertEquals("Ny aroma", unresolved.conflicts.single().incoming)
        assertEquals("Lokal aroma", resolved.style().profile?.aroma)
    }

    @Test
    fun `uses the parsed original to detect upstream changes in bundled styles`() {
        val parsed = original.copy(notes = "Originalfilens beskrivelse", vitals = StyleVitalsData(ogMin = 1039.0, ogMax = 1050.0))
        val manual = original.copy(notes = "Manuell beskrivelse", vitals = StyleVitalsData(ogMin = 1042.0, ogMax = 1050.0))
        val fresh = parsed.copy(vitals = StyleVitalsData(ogMin = 1039.0, ogMax = 1055.0))

        val unchanged =
            mergeStyleImport(version(fresh), listOf(category(original)), version(original), false, importSource = version(parsed))
        assertTrue(unchanged.conflicts.isEmpty())
        assertEquals(fresh, unchanged.style())

        val merged = mergeStyleImport(version(fresh), listOf(category(manual)), version(original), false, importSource = version(parsed))
        assertTrue(merged.conflicts.isEmpty())
        assertEquals(manual.notes, merged.style().notes)
        assertEquals(StyleVitalsData(ogMin = 1042.0, ogMax = 1055.0), merged.style().vitals)

        val changed = fresh.copy(notes = "Ny beskrivelse i filen")
        val conflict =
            mergeStyleImport(version(changed), listOf(category(manual)), version(original), false, importSource = version(parsed))
        assertEquals("1:A:notes", conflict.conflicts.single().key)
    }

    @Test
    fun `without source the saved style is not treated as a manual override`() {
        val manual = original.copy(notes = "Manuell beskrivelse")
        val fresh = original.copy(notes = "Ny kilde")
        val result = mergeStyleImport(version(fresh), listOf(category(manual)), null, false)
        assertTrue(result.conflicts.isEmpty())
        assertEquals("Ny kilde", result.style().notes)
    }

    @Test
    fun `copies entry fields to a renamed-code style and keeps the previous version fields`() {
        val field = StyleEntryField(UUID.randomUUID(), "Påmeldingsfelt for stil 13", StyleEntryFieldType.TEXT, true)
        val previousStyle = original.copy(code = "A", name = "Fruktøl", entryFields = listOf(field))
        val incomingStyle = original.copy(code = "1", name = "Fruktøl", entryFields = emptyList())
        val previousVersion = version(previousStyle)

        val merged = mergeStyleImport(version(incomingStyle), previousVersion.categories, null, false)

        assertEquals(listOf(field), merged.style().entryFields)
        assertEquals(
            listOf(field),
            previousVersion.categories
                .single()
                .styles
                .single()
                .entryFields,
        )
    }

    @Test
    fun `leaves duplicate imported styles untouched because their match is ambiguous`() {
        val duplicate = original.copy(notes = "Incoming text")
        val incoming = StyleVersionWrite("2027", listOf(category(duplicate).copy(styles = listOf(duplicate, duplicate))))
        val saved = original.copy(notes = "Local text")

        (val version, val conflicts) = mergeStyleImport(incoming, listOf(category(saved)), version(original), false)

        assertEquals(listOf(duplicate, duplicate), version.categories.single().styles)
        assertTrue(conflicts.isEmpty())
    }

    private fun merge(
        fresh: BeerStyleData,
        manual: BeerStyleData,
        choices: Map<String, StyleImportChoice> = emptyMap(),
    ) = mergeStyleImport(version(fresh), listOf(category(manual)), version(original), false, choices)

    private fun category(style: BeerStyleData) = StyleCategoryData(1, "Lager", listOf(style))

    private fun version(style: BeerStyleData) = StyleVersionWrite("2026", listOf(category(style)))

    private fun MergedStyleImport.style() =
        version.categories
            .single()
            .styles
            .single()
}
