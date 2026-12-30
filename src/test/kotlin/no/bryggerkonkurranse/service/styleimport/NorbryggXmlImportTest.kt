package no.bryggerkonkurranse.service.styleimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.xml.sax.SAXException

class NorbryggXmlImportTest {
    @Test
    fun `reads category and style data while defaulting a missing category number`() {
        val xml =
            """
            <styles xmlns="https://norbrygg.no/typedefinisjoner">
              <version>2026-12-02</version>
              <type>
                <type_name>Lager</type_name>
                <style>
                  <name>Testlager</name><style_letter>A</style_letter>
                  <updated>2026-12-03</updated><updated_notes>Fresh wording</updated_notes><notes>Style notes</notes>
                  <vitals><og_min>1044</og_min><og_max>1050</og_max><abv_max>5.5</abv_max></vitals>
                  <profile><aroma>Malt</aroma><look>Gold</look><flavor>Dry</flavor><mouthfeel>Light</mouthfeel><examples>Example</examples></profile>
                </style>
              </type>
            </styles>
            """.trimIndent()

        val version = NorbryggXmlImport.read(xml.toByteArray())

        assertEquals("2026-12-02", version.label)
        assertEquals(1, version.categories.single().number)
        assertEquals("Lager", version.categories.single().name)
        assertEquals(
            "Testlager",
            version.categories
                .single()
                .styles
                .single()
                .name,
        )
        (val updated, val updatedNotes, val notes, val vitals, val profile) =
            version.categories
                .single()
                .styles
                .single()
        assertEquals(1044.0, vitals?.ogMin)
        assertEquals(5.5, vitals?.abvMax)
        assertEquals(java.time.LocalDate.parse("2026-12-03"), updated)
        assertEquals("Fresh wording", updatedNotes)
        assertEquals("Style notes", notes)
        assertEquals("Malt", profile?.aroma)
        assertEquals("Gold", profile?.look)
        assertEquals("Dry", profile?.flavor)
        assertEquals("Light", profile?.mouthfeel)
        assertEquals("Example", profile?.examples)
    }

    @Test
    fun `rejects an external doctype before parsing the document`() {
        val xml = "<!DOCTYPE styles SYSTEM \"file:///dev/null\"><styles xmlns=\"https://norbrygg.no/typedefinisjoner\"/>"

        assertThrows(SAXException::class.java) { NorbryggXmlImport.read(xml.toByteArray()) }
    }
}
