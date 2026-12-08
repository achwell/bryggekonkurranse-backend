package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import jakarta.validation.groups.Default
import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy
import tools.jackson.databind.annotation.JsonNaming
import java.util.Locale

internal fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)

@JsonNaming(SnakeCaseStrategy::class)
@Schema(description = "Personopplysninger. Obligatoriske felt må fylles inn ved registrering og oppdatering.")
data class ProfileFields(
    @field:NotBlank(groups = [CompleteProfile::class])
    @field:Size(max = 100, groups = [CompleteProfile::class])
    @field:Schema(description = "Fornavn", requiredMode = RequiredMode.REQUIRED)
    val firstName: String? = null,
    @field:Size(max = 100, groups = [CompleteProfile::class])
    @field:Schema(description = "Mellomnavn", requiredMode = RequiredMode.NOT_REQUIRED)
    val middleName: String? = null,
    @field:NotBlank(groups = [CompleteProfile::class])
    @field:Size(max = 100, groups = [CompleteProfile::class])
    @field:Schema(description = "Etternavn", requiredMode = RequiredMode.REQUIRED)
    val lastName: String? = null,
    @field:NotBlank(groups = [CompleteProfile::class])
    @field:Size(max = 255, groups = [CompleteProfile::class])
    @field:Schema(description = "Gateadresse", requiredMode = RequiredMode.REQUIRED)
    val address: String? = null,
    @field:NotBlank(groups = [CompleteProfile::class])
    @field:Pattern(regexp = "^[0-9]{4}$", groups = [CompleteProfile::class])
    @field:Schema(
        description = "Postnummer med nøyaktig fire siffer, inkludert eventuelle innledende nuller",
        requiredMode = RequiredMode.REQUIRED,
    )
    val zip: String? = null,
    @field:NotBlank(groups = [CompleteProfile::class])
    @field:Size(max = 100, groups = [CompleteProfile::class])
    @field:Schema(description = "Poststed", requiredMode = RequiredMode.REQUIRED)
    val city: String? = null,
    @field:NotBlank(groups = [CompleteProfile::class])
    @field:Pattern(regexp = "^\\+[1-9](?: ?[0-9]){8,14}$", groups = [CompleteProfile::class])
    @field:Schema(description = "Telefonnummer med landskode og 8–15 sifre", example = "+47 12345678", requiredMode = RequiredMode.REQUIRED)
    val phone: String? = null,
    @field:NotBlank(groups = [CompleteProfile::class])
    @field:Email(groups = [CompleteProfile::class])
    @field:Size(max = 254, groups = [CompleteProfile::class])
    @field:Schema(description = "E-postadresse", format = "email", requiredMode = RequiredMode.REQUIRED)
    val email: String? = null,
    @field:Size(max = 160)
    val breweryName: String? = null,
    @field:Size(max = 5)
    val judgeQualifications: List<JudgeQualification> = emptyList(),
) {
    fun normalized() =
        ProfileFields(
            firstName = firstName?.trim(),
            middleName = middleName?.trim()?.takeIf(String::isNotEmpty),
            lastName = lastName?.trim(),
            address = address?.trim(),
            zip = zip?.trim(),
            city = city?.trim(),
            phone = phone?.trim(),
            email = email?.let(::normalizeEmail),
            breweryName = breweryName?.trim()?.takeIf(String::isNotEmpty),
            judgeQualifications = judgeQualifications,
        )

    fun fullName(): String = listOfNotNull(firstName, middleName, lastName).joinToString(" ")
}
