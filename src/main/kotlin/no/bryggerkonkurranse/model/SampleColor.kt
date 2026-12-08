package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(enumAsRef = true)
enum class SampleColor {
    LIGHT_STRAW,
    STRAW,
    GOLD,
    AMBER,
    COPPER,
    DARK_COPPER,
    RED_BROWN,
    DARK_BROWN,
    BROWN_BLACK,
    BLACK,
    PINK,
    RED,
}
