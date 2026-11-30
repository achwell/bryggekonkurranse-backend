package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class StyleProfile(
    @field:Column(columnDefinition = "TEXT") val aroma: String? = null,
    @field:Column(columnDefinition = "TEXT") val look: String? = null,
    @field:Column(columnDefinition = "TEXT") val flavor: String? = null,
    @field:Column(columnDefinition = "TEXT") val mouthfeel: String? = null,
    @field:Column(columnDefinition = "TEXT") val examples: String? = null,
)
