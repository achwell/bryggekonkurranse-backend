package no.bryggerkonkurranse.service.styleimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class NorbryggVitalsParserTest {
    @Test
    fun `parses decimal ranges and scales gravity values`() {
        val vitals = NorbryggVitalsParser.parse("1,044–1,050 1.008–1.012 4,5–5,3 18–25 6–12")

        assertEquals(1044.0, vitals?.ogMin)
        assertEquals(1050.0, vitals?.ogMax)
        assertEquals(1008.0, vitals?.fgMin)
        assertEquals(1012.0, vitals?.fgMax)
        assertEquals(4.5, vitals?.abvMin)
        assertEquals(5.3, vitals?.abvMax)
        assertEquals(18.0, vitals?.ibuMin)
        assertEquals(25.0, vitals?.ibuMax)
        assertEquals(6.0, vitals?.ebcMin)
        assertEquals(12.0, vitals?.ebcMax)
    }

    @Test
    fun `returns null when the PDF row does not contain all five columns`() {
        assertNull(NorbryggVitalsParser.parse("1040–1050 1008–1012 4,5–5,3 18–25"))
    }
}
