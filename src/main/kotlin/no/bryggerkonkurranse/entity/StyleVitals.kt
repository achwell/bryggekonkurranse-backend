package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class StyleVitals(
    @field:Column(name = "og_min") var ogMin: Double? = null,
    @field:Column(name = "og_max") var ogMax: Double? = null,
    @field:Column(name = "fg_min") var fgMin: Double? = null,
    @field:Column(name = "fg_max") var fgMax: Double? = null,
    @field:Column(name = "abv_min") var abvMin: Double? = null,
    @field:Column(name = "abv_max") var abvMax: Double? = null,
    @field:Column(name = "ibu_min") var ibuMin: Double? = null,
    @field:Column(name = "ibu_max") var ibuMax: Double? = null,
    @field:Column(name = "ebc_min") var ebcMin: Double? = null,
    @field:Column(name = "ebc_max") var ebcMax: Double? = null,
)
