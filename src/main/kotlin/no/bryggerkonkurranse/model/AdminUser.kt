package no.bryggerkonkurranse.model

import jakarta.validation.Valid
import java.util.UUID

data class AdminUser(
    val id: UUID,
    val displayName: String,
    val profile: ProfileFields,
    val roles: List<Role>,
)

data class AdminUserUpdate(
    @field:Valid
    val profile: ProfileFields,
    val roles: Set<Role?>,
)
