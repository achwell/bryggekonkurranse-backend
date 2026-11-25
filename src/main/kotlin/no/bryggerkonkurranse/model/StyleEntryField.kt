package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

@Schema(enumAsRef = true)
enum class StyleEntryFieldType {
    TEXT,
    BASE_STYLE,
}

data class StyleEntryField(
    val id: UUID,
    @field:NotBlank @field:Size(max = 120) val label: String,
    val type: StyleEntryFieldType,
    val required: Boolean,
)

data class EntryFieldValue(
    val field: StyleEntryField,
    val value: String?,
    val displayValue: String?,
)

data class EntryFieldOptions(val fields: List<StyleEntryField>, val baseStyles: List<BaseStyleChoice>)

data class BaseStyleChoice(
    val id: UUID,
    val categoryNumber: Int,
    val code: String,
    val name: String,
    val versionLabel: String,
)
