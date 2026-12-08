package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeverageType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.xml.sax.SAXException

class StyleImportTest {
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
        val imported = StyleImport.read(xml.toByteArray(), BeverageType.BEER, null)
        assertEquals("Norbrygg XML", imported.format)
        val result = imported.version
        val style =
            result.categories
                .single()!!
                .styles
                .single()!!
        assertEquals("2026-12-02", result.label)
        assertEquals(1044.0, style.vitals?.ogMin)
        assertEquals("Malt", style.profile?.aroma)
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
        val newest = bjcp(text, BeverageType.CIDER, null)
        assertEquals("2025", newest.label)
        val firstStyle =
            newest.categories
                .first()!!
                .styles
                .single()!!
        assertEquals(1035.0, firstStyle.vitals?.ogMin)
        assertEquals("Fresh apples.", firstStyle.profile?.flavor)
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
                for ((index, title) in styles.withIndex()) {
                    appendLine(if (index == 0) title.replace(" Ale ", "\nAle ") else title)
                    appendLine("Color: Golden")
                    appendLine("Original Gravity (°Plato) 1.033-1.038")
                }
            }
        val result = brewersAssociation(text)
        val importedStyles = result.categories.single()!!.styles
        assertEquals(18, importedStyles.size)
        assertEquals("Color: Golden", importedStyles.first()?.profile?.look)
        assertEquals(1038.0, importedStyles.first()?.vitals?.ogMax)
        assertThrows(IllegalArgumentException::class.java) {
            brewersAssociation(text.replace("Test Ale 18\nColor", "Other heading\nColor"))
        }
    }
}
