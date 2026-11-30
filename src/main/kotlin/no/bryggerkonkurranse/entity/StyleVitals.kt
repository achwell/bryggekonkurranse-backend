package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class StyleVitals(
    @field:Column(name = "og_min") val ogMin: Double? = null,
    @field:Column(name = "og_max") val ogMax: Double? = null,
    @field:Column(name = "fg_min") val fgMin: Double? = null,
    @field:Column(name = "fg_max") val fgMax: Double? = null,
    @field:Column(name = "abv_min") val abvMin: Double? = null,
    @field:Column(name = "abv_max") val abvMax: Double? = null,
    @field:Column(name = "ibu_min") val ibuMin: Double? = null,
    @field:Column(name = "ibu_max") val ibuMax: Double? = null,
    @field:Column(name = "ebc_min") val ebcMin: Double? = null,
    @field:Column(name = "ebc_max") val ebcMax: Double? = null,
)
