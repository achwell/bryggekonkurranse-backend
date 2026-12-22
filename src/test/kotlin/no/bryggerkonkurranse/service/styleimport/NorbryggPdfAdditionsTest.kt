package no.bryggerkonkurranse.service.styleimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NorbryggPdfAdditionsTest {
    @Test
    fun `extracts named add-on styles from update sections after the last regular style`() {
        val lines =
            buildList {
                add("12C Gardsøl")
                add("Eksempler")
                for (index in 1..6) {
                    add("Oppdatert: 2026-12-07.")
                    add("Beskrivelse $index.")
                    add("Aroma")
                    add("Aroma $index.")
                }
            }

        val additions = NorbryggPdfAdditions.parse(lines)

        assertEquals(
            listOf("Frukt/grønnsaksøl", "Krydret øl", "Trelagret øl", "Andre røykøl", "Andre tilsetninger"),
            additions.map { it.name },
        )
        assertEquals((1..5).map(Int::toString), additions.map { it.code })
        assertTrue(additions.all { it.profile?.aroma?.startsWith("Aroma ") == true })
    }

    @Test
    fun `returns no add-on styles when the PDF has no add-on section`() {
        assertTrue(NorbryggPdfAdditions.parse(listOf("12C Gardsøl", "Eksempler", "Ingen tillegg" )).isEmpty())
    }
}
