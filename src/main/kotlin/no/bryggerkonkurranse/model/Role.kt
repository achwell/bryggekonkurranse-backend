package no.bryggerkonkurranse.model

import com.fasterxml.jackson.annotation.JsonValue
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.persistence.EnumeratedValue

@Schema(name = "Role", enumAsRef = true)
enum class Role(
    @get:JsonValue
    @field:EnumeratedValue
    val code: String,
) {
    ADMIN("ADMIN"),
    ORGANIZER("ORGANIZER"),
    BREWER("BREWER"),
    JUDGE("JUDGE"),
}
