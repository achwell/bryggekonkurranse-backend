package no.bryggerkonkurranse.service

import jakarta.validation.Validator
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.mapper.toModel
import no.bryggerkonkurranse.mapper.toSummary
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Profile
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.repository.OrganizationRepository
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class CurrentUserProfileService(
    private val validator: Validator,
    private val pictures: ProfilePictureService,
    private val organizations: OrganizationRepository,
) {
    fun profile(user: User): Profile {
        val fields = user.profile?.toModel() ?: ProfileFields()
        val userId = checkNotNull(user.id)
        val (source, url, customAvailable) = pictures.selection(user)
        val isJudge = user.organizations.any { it.role == OrganizationRole.JUDGE }
        val qualifications = if (isJudge) user.effectiveJudgeQualifications() else emptyList()
        val visibleMemberships = if (user.isMaster()) user.organizations else user.organizations.filter { !it.organization.locked }
        val organizationSummaries =
            visibleMemberships
                .groupBy { it.organization.id }
                .map { (_, memberships) ->
                    memberships.first().organization.toSummary(memberships.mapNotNull { it.role }.distinct())
                }.toMutableList()
        val hasNonDemoMembership = visibleMemberships.any { it.organization.id != DEMO_ORGANIZATION_ID }
        if (hasNonDemoMembership) organizationSummaries.removeIf { it.id == DEMO_ORGANIZATION_ID }
        if (user.isMaster()) {
            val known = organizationSummaries.map { it.id }.toSet()
            val unknownOrganizations =
                organizations.findAll().filter { it.id !in known && !(hasNonDemoMembership && it.id == DEMO_ORGANIZATION_ID) }
            unknownOrganizations.forEach { organization ->
                organizationSummaries.add(organization.toSummary())
            }
        }
        return Profile(
            organizations = organizationSummaries.sortedBy { it.name },
            id = userId,
            name = fields.fullName().ifBlank { user.displayName },
            roles = user.roles.sorted(),
            profileComplete = validator.validate(fields, CompleteProfile::class.java).isEmpty(),
            profile = fields,
            pictureUrl = url,
            pictureSource = source,
            customPictureAvailable = customAvailable,
            judgeQualifications = qualifications,
        )
    }

    private companion object {
        val DEMO_ORGANIZATION_ID: UUID = UUID.fromString("00000000-0000-0000-0000-000000000001")
    }
}
