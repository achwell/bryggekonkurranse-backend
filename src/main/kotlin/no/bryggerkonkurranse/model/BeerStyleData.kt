package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class BeerStyleData(
    @field:Pattern(regexp = "[A-Z0-9]{1,16}") val code: String,
    @field:NotBlank @field:Size(max = 160) val name: String,
    val updated: LocalDate? = null,
    @field:Size(max = 8000) val updatedNotes: String? = null,
    @field:Size(max = 8000) val notes: String? = null,
    @field:Valid val vitals: StyleVitalsData? = null,
    @field:Valid val profile: StyleProfileData? = null,
    @field:Valid @field:Size(max = 30) val entryFields: List<StyleEntryField> = emptyList(),
)
