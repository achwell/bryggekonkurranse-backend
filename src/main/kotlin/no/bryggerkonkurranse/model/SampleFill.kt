package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(enumAsRef = true)
enum class SampleFill { LOW, NORMAL, HIGH, TO_TOP }
