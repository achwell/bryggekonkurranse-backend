package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.EntryMeasurements
import no.bryggerkonkurranse.entity.RecordedEntryField
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.BeverageType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

class BeerEntryFieldUpdateServiceTest {
    private val styles = mockk<BeerEntryStyleService>()
    private val submissions = mockk<BeerEntrySubmissionService>()
    private val measurements = mockk<BeerEntryMeasurementService>()
    private val service = BeerEntryFieldUpdateService(styles, submissions, measurements)

    @Test
    fun `preserves stored measurements and fields when no replacements are supplied`() {
        val entry = mockk<BeerEntry>(relaxed = true)
        val storedMeasurements = EntryMeasurements(abv = 5.0, ibu = 30.0, ebc = 10.0)
        val savedField = mockk<RecordedEntryField>()
        val fields = mutableListOf(savedField)
        every { entry.beverageType } returns BeverageType.BEER
        every { entry.measurements } returns storedMeasurements
        every { entry.fieldValues } returns fields
        every { measurements.measurements(any(), any(), any()) } returns null
        val body = BeerEntryWrite(name = "Entry", styleId = UUID.randomUUID())

        service.updateMeasurementsAndFields(entry, body)

        verify { entry.measurements = storedMeasurements }
        assertEquals(listOf(savedField), fields)
        verify(exactly = 0) { styles.lockStyle(any()) }
        verify(exactly = 0) { submissions.recordFields(any(), any()) }
    }

    @Test
    fun `replaces custom fields when submitted values are provided`() {
        val entry = mockk<BeerEntry>(relaxed = true)
        val style = mockk<BeerStyle>()
        val previousField = mockk<RecordedEntryField>()
        val replacement = mockk<RecordedEntryField>()
        val fields = mutableListOf(previousField)
        val styleId = UUID.randomUUID()
        val submitted = mapOf(UUID.randomUUID() to "value")
        every { entry.beverageType } returns BeverageType.BEER
        every { entry.measurements } returns null
        every { entry.fieldValues } returns fields
        every { entry.catalogStyle } returns style
        every { measurements.measurements(any(), any(), any()) } returns null
        every { submissions.recordFields(style, submitted) } returns listOf(replacement)
        every { styles.lockStyle(styleId) } returns Unit
        val body = BeerEntryWrite(name = "Entry", styleId = styleId, fieldValues = submitted)

        service.updateMeasurementsAndFields(entry, body)

        assertEquals(listOf(replacement), fields)
        verify(exactly = 1) { styles.lockStyle(styleId) }
        verify(exactly = 1) { submissions.recordFields(style, submitted) }
    }
}
