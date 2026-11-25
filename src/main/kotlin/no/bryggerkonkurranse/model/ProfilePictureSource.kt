package no.bryggerkonkurranse.model

import com.fasterxml.jackson.annotation.JsonValue
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.persistence.EnumeratedValue

@Schema(name = "ProfilePictureSource", enumAsRef = true)
enum class ProfilePictureSource(
    @get:JsonValue
    @field:EnumeratedValue
    val code: String,
) {
    CUSTOM("CUSTOM"),
    NONE("NONE"),
}
