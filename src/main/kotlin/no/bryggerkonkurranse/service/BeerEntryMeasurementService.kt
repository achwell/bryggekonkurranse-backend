package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.EntryMeasurements
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.BeverageType
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException

@Service
class BeerEntryMeasurementService {
    fun measurements(
        body: BeerEntryWrite,
        type: BeverageType,
        required: Boolean,
    ): EntryMeasurements? {
        val supplied =
            body.abv != null || body.ibu != null || body.ebc != null || body.brewDate != null ||
                body.productionDate != null || body.sweetness != null || body.carbonation != null
        if (!required && !supplied) return null
        if (type == BeverageType.BEER) {
            if (body.productionDate != null || body.sweetness != null || body.carbonation != null) {
                throw invalidFields(backendText("backendBeerDateOnly"))
            }
            if (body.abv == null || body.ibu == null || body.ebc == null || body.brewDate == null) {
                throw invalidFields(backendText("backendBeerMeasurementsRequired"))
            }
            return EntryMeasurements(abv = body.abv, ibu = body.ibu, ebc = body.ebc, brewDate = body.brewDate)
        }
        if (body.ibu != null || body.ebc != null || body.brewDate != null) {
            throw invalidFields(backendText("backendBeerMeasurementsOnly"))
        }
        if (body.abv == null || body.productionDate == null || body.sweetness == null || body.carbonation == null) {
            throw invalidFields(backendText("backendMeadMeasurementsRequired"))
        }
        return EntryMeasurements(
            abv = body.abv,
            productionDate = body.productionDate,
            sweetness = body.sweetness,
            carbonation = body.carbonation,
        )
    }

    private fun invalidFields(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)
}
