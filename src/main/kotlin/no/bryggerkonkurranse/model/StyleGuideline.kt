package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.util.UUID

data class StyleGuidelineSummary(
    val id: UUID,
    val name: String,
    val beverageType: BeverageType,
    val isDefault: Boolean,
)

data class StyleGuidelineDetails(
    val id: UUID,
    val name: String,
    val beverageType: BeverageType,
    val versions: List<StyleVersionSummary>,
    val isDefault: Boolean,
)

data class StyleVersionSummary(val id: UUID, val label: String, val isDefault: Boolean, val hasOriginalSource: Boolean)

data class StyleGuidelineWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    val beverageType: BeverageType? = null,
)

data class StyleVersionWrite(
    @field:NotBlank @field:Size(max = 80) val label: String,
    @field:Valid val categories: List<StyleCategoryData?>,
)

data class StyleVersionDetails(val id: UUID, val label: String, val categories: List<StyleCategoryData>)

data class StyleImportPreview(
    val format: String,
    val edition: String,
    val versionLabel: String,
    val categoryCount: Int,
    val styleCount: Int,
    val categories: List<StyleCategoryData>,
    val versionNameInUse: Boolean,
    val previousVersion: StyleVersionSummary?,
    val conflicts: List<StyleImportConflict>,
    val revision: String,
    val previousSourceAvailable: Boolean,
)

data class StyleImportConflict(
    val key: String,
    val categoryNumber: Int,
    val styleCode: String,
    val styleName: String,
    val field: String,
    val source: String?,
    val local: String?,
    val incoming: String?,
)

enum class StyleImportChoice { LOCAL, IMPORT }

data class StyleImportResolution(val revision: String, val choices: Map<String, StyleImportChoice>)

data class StyleCategoryData(
    @field:Positive val number: Int,
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:Valid val styles: List<BeerStyleData?>,
)

data class BeerStyleData(
    @field:Pattern(regexp = "[A-Z0-9]{1,16}") val code: String,
    @field:NotBlank @field:Size(max = 160) val name: String,
    val updated: LocalDate? = null,
    @field:Size(max = 8000) val updatedNotes: String? = null,
    @field:Size(max = 8000) val notes: String? = null,
    @field:Valid val vitals: StyleVitalsData? = null,
    @field:Valid val profile: StyleProfileData? = null,
    @field:Valid @field:Size(max = 30) val entryFields: List<StyleEntryField?> = emptyList(),
)

data class StyleVitalsData(
    @field:Digits(integer = 5, fraction = 3) val ogMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ogMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val fgMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val fgMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val abvMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val abvMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ibuMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ibuMax: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ebcMin: Double? = null,
    @field:Digits(integer = 5, fraction = 3) val ebcMax: Double? = null,
)

data class StyleProfileData(
    @field:Size(max = 8000) val aroma: String? = null,
    @field:Size(max = 8000) val look: String? = null,
    @field:Size(max = 8000) val flavor: String? = null,
    @field:Size(max = 8000) val mouthfeel: String? = null,
    @field:Size(max = 8000) val examples: String? = null,
)
