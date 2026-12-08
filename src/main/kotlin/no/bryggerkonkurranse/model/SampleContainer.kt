package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(enumAsRef = true)
enum class SampleContainer { GLASS_BOTTLE, PET_BOTTLE, CAN }
