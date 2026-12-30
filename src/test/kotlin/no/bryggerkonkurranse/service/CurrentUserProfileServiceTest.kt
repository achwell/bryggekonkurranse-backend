package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import jakarta.validation.Validator
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.ProfilePictureSource
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.OrganizationRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID
import no.bryggerkonkurranse.entity.ProfileFields as EntityProfileFields

class CurrentUserProfileServiceTest {
    @Test
    fun `hides locked organizations from non master profile`() {
        val userId = UUID.randomUUID()
        val visibleOrganization = organization("Open organization", locked = false)
        val lockedOrganization = organization("Locked organization", locked = true)
        val user = user(userId, isMaster = false)
        every { user.organizations } returns
            mutableSetOf(
                OrganizationMembership(visibleOrganization, user, OrganizationRole.ADMIN),
                OrganizationMembership(lockedOrganization, user, OrganizationRole.JUDGE),
            )
        every { user.effectiveJudgeQualifications() } returns listOf(JudgeQualification.BJCP)
        val service = service()

        (val organizations, val id, val name, val judgeQualifications) = service.profile(user)

        assertEquals(userId, id)
        assertEquals("Ada Lovelace", name)
        assertEquals(listOf("Open organization"), organizations.map { it.name })
        assertEquals(listOf(JudgeQualification.BJCP), judgeQualifications)
    }

    @Test
    fun `master profile includes locked memberships and organizations without memberships`() {
        val lockedOrganization = organization("Locked organization", locked = true)
        val unassignedOrganization = organization("Other organization", locked = false)
        val user = user(UUID.randomUUID(), isMaster = true)
        every { user.organizations } returns mutableSetOf(OrganizationMembership(lockedOrganization, user, OrganizationRole.JUDGE))
        every { user.effectiveJudgeQualifications() } returns listOf(JudgeQualification.BJCP)
        val service = service(listOf(unassignedOrganization))

        (val organizations, val judgeQualifications) = service.profile(user)

        assertEquals(listOf("Locked organization", "Other organization"), organizations.map { it.name })
        assertEquals(listOf(JudgeQualification.BJCP), judgeQualifications)
        assertTrue(organizations.last().roles.isEmpty())
    }

    private fun service(allOrganizations: List<Organization> = emptyList()): CurrentUserProfileService {
        val validator =
            mockk<Validator> {
                every { validate(any<no.bryggerkonkurranse.model.ProfileFields>(), CompleteProfile::class.java) } returns emptySet()
            }
        val pictures =
            mockk<ProfilePictureService> {
                every { selection(any()) } returns PictureSelection(ProfilePictureSource.NONE, null, false)
            }
        val organizations = mockk<OrganizationRepository> { every { findAll() } returns allOrganizations }
        return CurrentUserProfileService(validator, pictures, organizations)
    }

    private fun user(
        userId: UUID,
        isMaster: Boolean,
    ): User {
        val user = mockk<User>()
        every { user.id } returns userId
        every { user.displayName } returns "Fallback name"
        every { user.profile } returns EntityProfileFields(firstName = "Ada", lastName = "Lovelace")
        every { user.roles } returns mutableSetOf(Role.BREWER)
        every { user.isMaster() } returns isMaster
        every { user.organizations } returns mutableSetOf()
        return user
    }

    private fun organization(
        name: String,
        locked: Boolean,
    ): Organization {
        val organization = mockk<Organization>()
        every { organization.id } returns UUID.randomUUID()
        every { organization.name } returns name
        every { organization.organizationNumber } returns "123456789"
        every { organization.logoDataUrl } returns null
        every { organization.locked } returns locked
        return organization
    }
}
