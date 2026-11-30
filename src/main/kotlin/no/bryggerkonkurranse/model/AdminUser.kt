package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import java.util.UUID

data class AdminUser(
    val id: UUID,
    val displayName: String,
    val profile: ProfileFields,
    val roles: List<Role>,
    val judgeQualifications: List<JudgeQualification>,
)

data class AdminUserUpdate(
    @field:Valid
    val profile: ProfileFields,
    val roles: Set<Role?>,
    val judgeQualifications: List<JudgeQualification?>? = null,
)
