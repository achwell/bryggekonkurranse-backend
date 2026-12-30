package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgingSiteServiceTest {
    @Test
    fun `updates a site and keeps assigned judges`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val judgeId = UUID.randomUUID()
        val site = JudgingSite(siteId, UUID.randomUUID(), 1, "Old name", listOf(judgeId))
        val assignments =
            mockk<JudgingAssignmentRepository> {
                every { findJudgeIdsAssignedToOpenRounds(competitionId, siteId) } returns setOf(judgeId.toString())
            }
        val service = service(site, assignments, listOf(judge(judgeId, active = true)))

        (val name, val judgeIds) = service.updateSite(competitionId, actorId, siteId, JudgingSiteWrite("  New name  ", listOf(judgeId)))

        assertEquals("New name", name)
        assertEquals(listOf(judgeId), judgeIds)
        verify { commands.updateSite(siteId, "New name", setOf(judgeId)) }
    }

    @Test
    fun `rejects removing a judge with an assignment in an open round`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val assignedJudgeId = UUID.randomUUID()
        val site = JudgingSite(siteId, UUID.randomUUID(), 1, "Site", listOf(assignedJudgeId))
        val assignments =
            mockk<JudgingAssignmentRepository> {
                every { findJudgeIdsAssignedToOpenRounds(competitionId, siteId) } returns setOf(assignedJudgeId.toString())
            }
        val service = service(site, assignments, emptyList())

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.updateSite(competitionId, actorId, siteId, JudgingSiteWrite("Site", emptyList()))
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { commands.updateSite(any(), any(), any()) }
    }

    private val commands = mockk<JudgingSiteCommandRepository>(relaxed = true)

    private fun service(
        site: JudgingSite,
        assignments: JudgingAssignmentRepository,
        judges: List<User>,
    ) = JudgingSiteService(
        competitionAccess =
            mockk {
                every { manageableCompetition(any(), any()) } returns
                    mockk<Competition> {
                        every { organization } returns mockk<Organization> { every { id } returns UUID.randomUUID() }
                    }
            },
        statusPolicy = mockk(relaxed = true),
        sites =
            mockk {
                every { this@mockk.site(any(), any(), true) } returns site
            },
        siteCommands = commands,
        assignments = assignments,
        users =
            mockk<UserRepository> {
                every { findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, any(), any()) } returns judges
            },
    )

    private fun judge(
        id: UUID,
        active: Boolean,
    ) = mockk<User> {
        every { this@mockk.id } returns id
        every { judgeActive } returns active
    }
}
