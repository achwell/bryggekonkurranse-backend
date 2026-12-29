package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Role
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgeCompetitionAccessPolicyTest {
    private val policy = JudgeCompetitionAccessPolicy()

    @Test
    fun `allows a judge from the competition organization`() {
        val [judge, competition] = judgeAndCompetition(OrganizationRole.JUDGE)

        assertDoesNotThrow { policy.requireJudge(judge, competition) }
    }

    @Test
    fun `rejects an organization member without judge role`() {
        val [judge, competition] = judgeAndCompetition(OrganizationRole.ORGANIZER)

        assertStatus(HttpStatus.FORBIDDEN) { policy.requireJudge(judge, competition) }
    }

    @Test
    fun `hides competitions belonging to locked organizations from non masters`() {
        val [judge, competition] = judgeAndCompetition(OrganizationRole.JUDGE, locked = true)

        assertStatus(HttpStatus.NOT_FOUND) { policy.requireJudge(judge, competition) }
    }

    @Test
    fun `demo fixture judge cannot judge for another organization`() {
        val organization = Organization("Other organization", "123456789")
        val judge =
            mockk<User> {
                every { id } returns UUID.fromString("e1000000-0000-4000-8000-000000000011")
                every { isMaster() } returns false
                every { organizations } returns mutableSetOf()
            }
        val competition =
            Competition(organizer = null, name = "Competition", eventDate = null, description = null, organization = organization)

        assertStatus(HttpStatus.NOT_FOUND) { policy.requireJudge(judge, competition) }
    }

    @Test
    fun `allows masters to access competitions in locked organizations`() {
        val [master, competition] = judgeAndCompetition(OrganizationRole.ORGANIZER, locked = true)
        master.roles.add(Role.MASTER)

        assertDoesNotThrow { policy.requireJudge(master, competition) }
    }

    private fun judgeAndCompetition(
        role: OrganizationRole,
        locked: Boolean = false,
    ): Pair<User, Competition> {
        val organization = Organization("Organization", "123456789").apply { this.locked = locked }
        val user = User("Judge")
        user.organizations.add(OrganizationMembership(organization, user, role))
        val competition =
            Competition(organizer = null, name = "Competition", eventDate = null, description = null, organization = organization)
        return user to competition
    }

    private fun assertStatus(
        status: HttpStatus,
        action: () -> Unit,
    ) {
        val exception = assertThrows(ResponseStatusException::class.java, action)
        assertEquals(status, HttpStatus.valueOf(exception.statusCode.value()))
    }
}
