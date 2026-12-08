package no.bryggerkonkurranse.model

import jakarta.validation.constraints.Size

data class StyleProfileData(
    @field:Size(max = 8000) val aroma: String? = null,
    @field:Size(max = 8000) val look: String? = null,
    @field:Size(max = 8000) val flavor: String? = null,
    @field:Size(max = 8000) val mouthfeel: String? = null,
    @field:Size(max = 8000) val examples: String? = null,
)
