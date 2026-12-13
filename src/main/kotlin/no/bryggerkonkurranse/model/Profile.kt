package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class Profile(
    val organizations: List<OrganizationSummary>,
    val id: UUID,
    val name: String,
    @field:ArraySchema(schema = Schema(implementation = Role::class), arraySchema = Schema(requiredMode = Schema.RequiredMode.REQUIRED))
    val roles: List<Role>,
    @field:Schema(description = "Om alle obligatoriske profilfelt er fylt inn og gyldige")
    val profileComplete: Boolean,
    val profile: ProfileFields,
    @field:Schema(description = "URL til profilbildet som er valgt", format = "uri")
    val pictureUrl: String?,
    @field:Schema(implementation = ProfilePictureSource::class, requiredMode = Schema.RequiredMode.REQUIRED)
    val pictureSource: ProfilePictureSource,
    val customPictureAvailable: Boolean,
    val judgeQualifications: List<JudgeQualification>,
)

data class OrganizationSummary(val id: UUID, val name: String, val roles: List<OrganizationRole>, val organizationNumber: String, val logoDataUrl: String?)
