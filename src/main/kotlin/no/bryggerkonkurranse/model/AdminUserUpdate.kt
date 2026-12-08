package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

data class AdminUserUpdate(
    @field:Valid
    val profile: ProfileFields,
    @field:NotEmpty @field:Size(max = 4) val roles: Set<Role>,
    @field:Size(max = 5) val judgeQualifications: List<JudgeQualification> = emptyList(),
)
