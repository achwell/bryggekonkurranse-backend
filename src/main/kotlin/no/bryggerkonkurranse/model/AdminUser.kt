package no.bryggerkonkurranse.model

import java.util.UUID

data class AdminUser(
    val id: UUID,
    val displayName: String,
    val profile: ProfileFields,
    val roles: List<Role>,
    val judgeQualifications: List<JudgeQualification>,
)
