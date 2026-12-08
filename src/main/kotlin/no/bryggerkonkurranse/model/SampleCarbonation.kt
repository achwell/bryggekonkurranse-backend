package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(enumAsRef = true)
enum class SampleCarbonation { FLAT, LOW, MEDIUM, HIGH, OVERCARBONATED }
