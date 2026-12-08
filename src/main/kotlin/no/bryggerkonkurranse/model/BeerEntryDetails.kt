package no.bryggerkonkurranse.model

import java.time.LocalDate
import java.util.UUID

data class BeerEntryDetails(
    val id: UUID,
    val name: String,
    val description: String?,
    val style: BeerEntryStyle,
    val beverageType: BeverageType,
    val abv: Double?,
    val ibu: Double?,
    val ebc: Double?,
    val brewDate: LocalDate?,
    val productionDate: LocalDate?,
    val sweetness: Sweetness?,
    val carbonation: Carbonation?,
    val customFields: List<EntryFieldValue>,
    val disqualificationComment: String?,
)
