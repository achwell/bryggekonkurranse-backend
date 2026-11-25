package no.bryggerkonkurranse.model

import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class BeerEntryWrite(
    @field:NotBlank @field:Size(max = 160) val name: String,
    @field:Size(max = 8000) val description: String? = null,
    val styleId: UUID,
    @field:DecimalMin("0") @field:DecimalMax("100") @field:Digits(integer = 3, fraction = 3)
    val abv: BigDecimal? = null,
    @field:DecimalMin("0") @field:Digits(integer = 5, fraction = 3)
    val ibu: BigDecimal? = null,
    @field:DecimalMin("0") @field:Digits(integer = 5, fraction = 3)
    val ebc: BigDecimal? = null,
    val brewDate: LocalDate? = null,
    val productionDate: LocalDate? = null,
    val sweetness: Sweetness? = null,
    val carbonation: Carbonation? = null,
    @field:Size(max = 30) val fieldValues: Map<UUID, String?>? = null,
)

data class BeerEntryDetails(
    val id: UUID,
    val name: String,
    val description: String?,
    val style: BeerEntryStyle,
    val beverageType: BeverageType,
    val abv: BigDecimal?,
    val ibu: BigDecimal?,
    val ebc: BigDecimal?,
    val brewDate: LocalDate?,
    val productionDate: LocalDate?,
    val sweetness: Sweetness?,
    val carbonation: Carbonation?,
    val customFields: List<EntryFieldValue>,
    val disqualificationComment: String?,
)

data class DisqualificationWrite(
    @field:NotBlank @field:Size(max = 8000) val comment: String,
)

data class BeerEntryStyle(
    val styleId: UUID,
    val versionId: UUID,
    val guidelineName: String,
    val versionLabel: String,
    val categoryNumber: Int,
    val categoryName: String,
    val code: String,
    val name: String,
)


data class EntryStyleOption(
    val styleId: UUID,
    val versionId: UUID,
    val guidelineName: String,
    val versionLabel: String,
    val categoryNumber: Int,
    val categoryName: String,
    val code: String,
    val name: String,
    val beverageType: BeverageType,
    val abvMin: BigDecimal?,
    val abvMax: BigDecimal?,
    val ibuMin: BigDecimal?,
    val ibuMax: BigDecimal?,
    val ebcMin: BigDecimal?,
    val ebcMax: BigDecimal?,
)
