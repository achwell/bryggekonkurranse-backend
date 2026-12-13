package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class StyleProfile(
    @field:Column(columnDefinition = "TEXT") var aroma: String? = null,
    @field:Column(columnDefinition = "TEXT") var look: String? = null,
    @field:Column(columnDefinition = "TEXT") var flavor: String? = null,
    @field:Column(columnDefinition = "TEXT") var mouthfeel: String? = null,
    @field:Column(columnDefinition = "TEXT") var examples: String? = null,
)
