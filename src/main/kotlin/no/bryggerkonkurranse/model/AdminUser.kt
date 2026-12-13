package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class AdminUser(
    val id: UUID,
    val displayName: String,
    val profile: ProfileFields,
    val roles: List<Role>,
    val organizations: List<OrganizationSummary>,
    val judgeQualifications: List<JudgeQualification>,
    @field:Schema(description = "Whether this judge can be selected for new judging assignments")
    val judgeActive: Boolean,
    val locked: Boolean,
)
