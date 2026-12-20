package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.model.BeerEntryWrite
import org.springframework.stereotype.Service

@Service
class BeerEntryFieldUpdateService(
    private val entryStyles: BeerEntryStyleService,
    private val submissions: BeerEntrySubmissionService,
    private val measurements: BeerEntryMeasurementService,
) {
    fun updateMeasurementsAndFields(
        entry: BeerEntry,
        body: BeerEntryWrite,
    ) {
        entry.measurements = measurements.measurements(body = body, type = entry.beverageType, required = false) ?: entry.measurements
        if (body.fieldValues.isNotEmpty() || entry.fieldValues.isEmpty()) {
            entryStyles.lockStyle(body.styleId)
            val recorded = submissions.recordFields(style = entry.catalogStyle, submitted = body.fieldValues)
            entry.fieldValues.clear()
            entry.fieldValues.addAll(recorded)
        }
    }
}
