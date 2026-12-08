package no.bryggerkonkurranse.model

import jakarta.validation.constraints.Digits

data class StyleVitalsData(
    @field:Digits(integer = 5, fraction = 3) val ogMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ogMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val fgMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val fgMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val abvMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val abvMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ibuMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ibuMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ebcMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ebcMax: Double? = null,
)
