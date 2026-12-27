package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.LocalAccount
import no.bryggerkonkurranse.model.AdminUser
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.ProfileFields

fun LocalAccount.toAdminUser(): AdminUser {
    val user = this.user
    val profile = user.profile?.toModel() ?: ProfileFields()
    return AdminUser(
        id = checkNotNull(user.id),
        displayName = profile.fullName().ifBlank { user.displayName },
        profile = profile,
        roles = user.roles.sorted(),
        organizations =
            user.organizations
                .groupBy { it.organization.id }
                .map { [_, memberships] ->
                    memberships.first().organization.toSummary(memberships.mapNotNull { it.role }.distinct())
                },
        judgeQualifications =
            if (user.organizations.any { it.role == OrganizationRole.JUDGE } || user.judgeQualifications.isNotEmpty()) {
                user.effectiveJudgeQualifications()
            } else {
                emptyList()
            },
        judgeActive = user.judgeActive,
        locked = user.locked,
    )
}
