package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(enumAsRef = true)
enum class JudgingStage {
    PRELIMINARY,
    CATEGORY_FINAL,
    OVERALL_FINAL,
}
