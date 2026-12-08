package no.bryggerkonkurranse.model

import java.time.LocalDate

data class EntryMeasurementsData(
    val abv: Double?,
    val ibu: Double?,
    val ebc: Double?,
    val brewDate: LocalDate?,
    val productionDate: LocalDate?,
    val sweetness: Sweetness?,
    val carbonation: Carbonation?,
)
