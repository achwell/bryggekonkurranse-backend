package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeverageType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.xml.sax.SAXException

class StyleImportTest {
    @Test
    fun `keeps Norbrygg vital columns separate and treats NaN as missing`() {
        val vitals = NorbryggVitalsParser.parse("1080– 1018–1032 8,0–NaN 50–100 25–60")
        assertEquals(1080.0, vitals?.ogMin)
        assertEquals(null, vitals?.ogMax)
        assertEquals(1018.0, vitals?.fgMin)
        assertEquals(1032.0, vitals?.fgMax)
        assertEquals(8.0, vitals?.abvMin)
        assertEquals(null, vitals?.abvMax)
    }

    @Test
    fun `parses Norbrygg PDF categories styles sections and vital ranges`() {
        (val label, val categories) =
            norbryggPdf(
                """
                Utgave 2026-12-07
                1 Lys lager
                1A Internasjonal lager
                Oppdatert: 2024-11-27. Mindre språklige endringer.
                OG FG Alk. % IBU EBC
                1044–1050 1008–1012 4,5–5,3 18–25 6–12
                Stilnotat.
                Fortsettelse av stilnotatet.
                Aroma
                Kornaktig malt.
                Farge/utseende
                Lys halmgul.
                Smak
                Balansert og tørr.
                Kropp
                Lett kropp.
                Eksempler
                Eksempeløl.
                """.trimIndent(),
                "2026-12-07",
            )

        assertEquals("2026-12-07", label)
        (val number, val name, val styles) = categories.single()
        assertEquals(1, number)
        assertEquals("Lys lager", name)
        (val code, val name1 = name, val updatedNotes, val notes, val vitals, val profile) = styles.single()
        assertEquals("A", code)
        assertEquals("Internasjonal lager", name1)
        assertEquals("Mindre språklige endringer.", updatedNotes)
        assertEquals(1044.0, vitals?.ogMin)
        assertEquals(1050.0, vitals?.ogMax)
        assertEquals(4.5, vitals?.abvMin)
        assertEquals(5.3, vitals?.abvMax)
        assertEquals("Stilnotat. Fortsettelse av stilnotatet.", notes)
        assertEquals("Kornaktig malt.", profile?.aroma)
        assertEquals("Lys halmgul.", profile?.look)
        assertEquals("Balansert og tørr.", profile?.flavor)
        assertEquals("Lett kropp.", profile?.mouthfeel)
        assertEquals("Eksempeløl.", profile?.examples)
    }

    @Test
    fun `parses Norbrygg PDF add-on styles from their update sections`() {
        val text =
            buildString {
                appendLine("1 Lys lager")
                appendLine("1A Internasjonal lager")
                appendLine("OG FG Alk. % IBU EBC")
                appendLine("1044–1050 1008–1012 4,5–5,3 18–25 6–12")
                appendLine("12 Norske tradisjonsøl")
                appendLine("12C Gardsøl")
                appendLine("Eksempler")
                for (i in 1..5) {
                    appendLine("Oppdatert: 2026-12-07.")
                    appendLine("Beskrivelse av tillegg $i.")
                    appendLine("Aroma")
                    appendLine("Aroma for tillegg $i.")
                }
            }

        (val number, val name, val styles) = norbryggPdf(text, "2026-12-07").categories.last()

        assertEquals(13, number)
        assertEquals("Tilsetninger i basis typedefinisjoner", name)
        assertEquals(
            listOf("Frukt/grønnsaksøl", "Krydret øl", "Trelagret øl", "Andre røykøl", "Andre tilsetninger"),
            styles.map { it.name },
        )
        assertEquals((1..5).map(Int::toString), styles.map { it.code })
        assertTrue(styles.all { it.profile?.aroma?.startsWith("Aroma for tillegg") == true })
    }

    @Test
    fun `rejects Norbrygg PDF text without style rows`() {
        assertThrows(IllegalArgumentException::class.java) {
            norbryggPdf("Utgave 2026-12-07\nIngen typedefinisjoner", "2026-12-07")
        }
    }

    @Test
    fun `imports Norbrygg XML and rejects other roots and document types`() {
        val xml =
            """
            <styles xmlns="https://norbrygg.no/typedefinisjoner">
              <version>2026-12-02</version>
              <type><type_number>1</type_number><type_name>Lager</type_name>
                <style><name>Testlager</name><style_letter>A</style_letter>
                  <vitals><og_min>1044</og_min><og_max>1050</og_max></vitals>
                  <profile><aroma>Malt</aroma></profile>
                </style>
              </type>
            </styles>
            """.trimIndent()
        (val format, val result = version) = StyleImport.read(xml.toByteArray(), BeverageType.BEER, null)
        assertEquals("Norbrygg XML", format)
        (val vitals, val profile) =
            result.categories
                .single()
                .styles
                .single()
        assertEquals("2026-12-02", result.label)
        assertEquals(1044.0, vitals?.ogMin)
        assertEquals("Malt", profile?.aroma)
        assertThrows(IllegalArgumentException::class.java) {
            StyleImport.read("<unrecognized />".toByteArray(), BeverageType.BEER, null)
        }
        assertThrows(SAXException::class.java) {
            StyleImport.read(("<!DOCTYPE styles SYSTEM \"file:///dev/null\">$xml").toByteArray(), BeverageType.BEER, null)
        }
    }

    @Test
    fun `selects BJCP edition by beverage and reads style sections`() {
        val text =
            listOf(2015, 2025).joinToString("\n") { year ->
                """
                BJCP $year Cider
                C1. TEST CATEGORY
                C1A. Test cider $year
                Aroma/Flavor:
                Fresh apples.
                Vital Statistics
                • OG: 1.035 - 1.050
                • ABV: 4.0 - 6.0%
                C2. SECOND CATEGORY
                C2A. Another style
                Appearance
                Clear.
                """.trimIndent()
            }
        (val label, val categories) = bjcp(text, BeverageType.CIDER, null)
        assertEquals("2025", label)
        (val vitals, val profile) =
            categories
                .first()
                .styles
                .single()
        assertEquals(1035.0, vitals?.ogMin)
        assertEquals("Fresh apples.", profile?.flavor)
        assertEquals("2015", bjcp(text, BeverageType.CIDER, "2015").label)
        assertThrows(IllegalArgumentException::class.java) { bjcp(text, BeverageType.MEAD, null) }
    }

    @Test
    fun `matches BA styles against contents and rejects a missing heading`() {
        val styles = (1..18).map { "Test Ale $it" }
        val text =
            buildString {
                appendLine("Brewers Association")
                appendLine("2026 Beer Style Guidelines")
                appendLine("Table of Contents")
                for (title in listOf("Ale Styles", "British Origin Ale Styles") + styles) appendLine("$title ....... 1")
                appendLine("ALE STYLES")
                appendLine("BRITISH ORIGIN ALE STYLES")
                for ([index, title] in styles.withIndex()) {
                    appendLine(if (index == 0) title.replace(" Ale ", "\nAle ") else title)
                    appendLine("Color: Golden")
                    appendLine("Original Gravity (°Plato) 1.033-1.038")
                }
            }
        val result = brewersAssociation(text)
        val importedStyles = result.categories.single().styles
        assertEquals(18, importedStyles.size)
        assertEquals("Color: Golden", importedStyles.first().profile?.look)
        assertEquals(1038.0, importedStyles.first().vitals?.ogMax)
        assertThrows(IllegalArgumentException::class.java) {
            brewersAssociation(text.replace("Test Ale 18\nColor", "Other heading\nColor"))
        }
    }
}
