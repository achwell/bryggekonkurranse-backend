package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(enumAsRef = true)
enum class SampleClarity { CLEAR, SLIGHT_HAZE, MODERATE_HAZE, HEAVY_HAZE, OPAQUE }
