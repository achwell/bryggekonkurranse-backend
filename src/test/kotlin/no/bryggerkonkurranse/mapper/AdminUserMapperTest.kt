package no.bryggerkonkurranse.mapper

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.LocalAccount
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.ProfileFields as EntityProfileFields
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Role
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class AdminUserMapperTest {
    @Test
    fun `groups memberships by organization and includes judge qualifications`() {
        val userId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val organization =
            mockk<Organization> {
                every { id } returns organizationId
                every { name } returns "Norbrygg"
                every { organizationNumber } returns "123456789"
                every { logoDataUrl } returns "data:image/png;base64,abc"
            }
        val user =
            mockk<User> {
                every { id } returns userId
                every { displayName } returns "Fallback"
                every { profile } returns EntityProfileFields(firstName = "Ada", lastName = "Lovelace")
                every { roles } returns mutableSetOf(Role.BREWER)
                every { judgeActive } returns false
                every { locked } returns true
                every { effectiveJudgeQualifications() } returns listOf(JudgeQualification.BJCP)
            }
        every { user.organizations } returns
            mutableSetOf(
                OrganizationMembership(organization, user, OrganizationRole.JUDGE),
                OrganizationMembership(organization, user, OrganizationRole.ADMIN),
            )

        val result = LocalAccount(passwordHash = "hash", user = user).toAdminUser()

        assertEquals(userId, result.id)
        assertEquals("Ada Lovelace", result.displayName)
        assertEquals(listOf(Role.BREWER), result.roles)
        assertEquals(1, result.organizations.size)
        assertEquals(organizationId, result.organizations.single().id)
        assertEquals(setOf(OrganizationRole.ADMIN, OrganizationRole.JUDGE), result.organizations.single().roles.toSet())
        assertEquals("123456789", result.organizations.single().organizationNumber)
        assertEquals("data:image/png;base64,abc", result.organizations.single().logoDataUrl)
        assertEquals(listOf(JudgeQualification.BJCP), result.judgeQualifications)
        assertFalse(result.judgeActive)
        assertTrue(result.locked)
    }

    @Test
    fun `uses display name and default profile when profile and judge membership are absent`() {
        val user =
            mockk<User> {
                every { id } returns UUID.randomUUID()
                every { displayName } returns "Fallback name"
                every { profile } returns null
                every { roles } returns mutableSetOf(Role.BREWER)
                every { organizations } returns mutableSetOf()
                every { judgeActive } returns true
                every { locked } returns false
            }

        val result = LocalAccount(passwordHash = "hash", user = user).toAdminUser()

        assertEquals("Fallback name", result.displayName)
        assertEquals(no.bryggerkonkurranse.model.ProfileFields(), result.profile)
        assertTrue(result.organizations.isEmpty())
        assertTrue(result.judgeQualifications.isEmpty())
    }
}
