package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgingPanelServiceTest {
    @Test
    fun `creates and links a site when the competition has none`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val site = JudgingSite(UUID.randomUUID(), UUID.randomUUID(), 1, "Category", emptyList())
        val judgeIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val panelSlot = slot<JudgingPanel>()
        val plan =
            mockk<JudgingPlanRepository>(relaxed = true) {
                every { sites(competitionId) } returns emptyList()
                every { ensureSiteForPanel(competitionId) } returns site
                every { panels(competitionId) } returns emptyList()
                every { insertPanel(competitionId, capture(panelSlot)) } just runs
            }
        val service = service(plan, judgeIds)

        val created = service.createPanel(competitionId, actorId, JudgingPanelWrite("Panel", judgeIds))

        assertEquals(site.id, created.siteId)
        assertEquals(site.id, panelSlot.captured.siteId)
        verify { plan.updateSite(site.id, site.name, judgeIds.toSet()) }
        verify { plan.insertPanel(competitionId, any()) }
    }

    @Test
    fun `updates panel name and members`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val panel = JudgingPanel(UUID.randomUUID(), siteId, "Old name", listOf(UUID.randomUUID(), UUID.randomUUID()))
        val judgeIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val updatedPanel = slot<JudgingPanel>()
        val plan =
            mockk<JudgingPlanRepository>(relaxed = true) {
                every { panelForUpdate(competitionId, panel.id, "New name") } returns
                    JudgingPlanRepository.PanelWithNameConflict(panel, nameTaken = false)
                every { site(competitionId, siteId) } returns JudgingSite(siteId, UUID.randomUUID(), 1, "Category", emptyList())
                every { updatePanel(capture(updatedPanel)) } just runs
            }
        val service = service(plan, judgeIds)

        val updated =
            service.updatePanel(
                competitionId,
                actorId,
                panel.id,
                JudgingPanelWrite("  New name  ", judgeIds),
            )

        assertEquals("New name", updated.name)
        assertEquals(judgeIds, updated.judgeIds)
        assertEquals(siteId, updated.siteId)
        assertEquals(updated, updatedPanel.captured)
    }

    @Test
    fun `deletes an existing panel`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val panel = JudgingPanel(UUID.randomUUID(), UUID.randomUUID(), "Panel", listOf(UUID.randomUUID(), UUID.randomUUID()))
        val plan =
            mockk<JudgingPlanRepository>(relaxed = true) {
                every { deletePanel(competitionId, panel.id) } returns 1
            }
        val service = service(plan, panel.judgeIds)

        service.deletePanel(competitionId, actorId, panel.id)

        verify { plan.deletePanel(competitionId, panel.id) }
    }

    @Test
    fun `does not allow inactive judges in a new panel`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val judgeIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val judges =
            judgeIds.mapIndexed { index, judgeId ->
                mockk<User> {
                    every { id } returns judgeId
                    every { judgeActive } returns (index == 0)
                }
            }
        val plan = mockk<JudgingPlanRepository>(relaxed = true)
        val users =
            mockk<UserRepository> {
                every { findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, any(), judgeIds.toSet()) } returns judges
            }
        val competitionService =
            mockk<CompetitionService> {
                every { manageableCompetition(any(), any()) } returns competitionWithOrganization()
                every {
                    requireCompetitionStatus(any(), CompetitionStatus.PLANNING, CompetitionStatus.REGISTRATION, CompetitionStatus.JUDGING)
                } returns mockk(relaxed = true)
            }
        val service =
            JudgingPlanService(
                competitionService,
                plan,
                mockk<BeerEntryRepository>(relaxed = true),
                mockk<JudgingAssignmentRepository>(relaxed = true),
                users,
                mockk<CompetitionResultRepository>(relaxed = true),
            )

        assertThrows(ResponseStatusException::class.java) {
            service.createPanel(competitionId, actorId, JudgingPanelWrite("Panel", judgeIds))
        }
    }

    @Test
    fun `does not allow adding an inactive judge to an existing panel`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val existingJudgeIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val inactiveJudgeId = UUID.randomUUID()
        val panel = JudgingPanel(UUID.randomUUID(), siteId, "Panel", existingJudgeIds)
        val judges =
            (existingJudgeIds + inactiveJudgeId).map { judgeId ->
                mockk<User> {
                    every { id } returns judgeId
                    every { judgeActive } returns (judgeId != inactiveJudgeId)
                }
            }
        val plan =
            mockk<JudgingPlanRepository>(relaxed = true) {
                every { panelForUpdate(competitionId, panel.id, "Panel") } returns
                    JudgingPlanRepository.PanelWithNameConflict(panel, nameTaken = false)
                every { site(competitionId, siteId) } returns JudgingSite(siteId, UUID.randomUUID(), 1, "Category", emptyList())
            }
        val users =
            mockk<UserRepository> {
                every {
                    findAllWithOrganizationRoleAndIdIn(
                        OrganizationRole.JUDGE,
                        any(),
                        setOf(existingJudgeIds[0], inactiveJudgeId),
                    )
                } returns
                    listOf(judges[0], judges[2])
            }
        val competitionService =
            mockk<CompetitionService> {
                every { manageableCompetition(any(), any()) } returns competitionWithOrganization()
                every {
                    requireCompetitionStatus(any(), CompetitionStatus.PLANNING, CompetitionStatus.REGISTRATION, CompetitionStatus.JUDGING)
                } returns mockk(relaxed = true)
            }
        val service =
            JudgingPlanService(
                competitionService,
                plan,
                mockk<BeerEntryRepository>(relaxed = true),
                mockk<JudgingAssignmentRepository>(relaxed = true),
                users,
                mockk<CompetitionResultRepository>(relaxed = true),
            )

        assertThrows(ResponseStatusException::class.java) {
            service.updatePanel(
                competitionId,
                actorId,
                panel.id,
                JudgingPanelWrite("Panel", listOf(existingJudgeIds[0], inactiveJudgeId)),
            )
        }
    }

    private fun service(
        plan: JudgingPlanRepository,
        judgeIds: List<UUID>,
    ): JudgingPlanService {
        val users =
            mockk<UserRepository> {
                every { findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, any(), judgeIds.toSet()) } returns
                    judgeIds.map { judgeId ->
                        mockk<User> {
                            every { id } returns judgeId
                            every { judgeActive } returns true
                        }
                    }
            }
        val competitionService =
            mockk<CompetitionService> {
                every { manageableCompetition(any(), any()) } returns competitionWithOrganization()
                every {
                    requireCompetitionStatus(any(), CompetitionStatus.PLANNING, CompetitionStatus.REGISTRATION, CompetitionStatus.JUDGING)
                } returns mockk(relaxed = true)
            }
        return JudgingPlanService(
            competitionService,
            plan,
            mockk<BeerEntryRepository>(relaxed = true),
            mockk<JudgingAssignmentRepository>(relaxed = true),
            users,
            mockk<CompetitionResultRepository>(relaxed = true),
        )
    }

    private fun competitionWithOrganization(): Competition =
        mockk {
            every { organization } returns mockk<Organization> { every { id } returns UUID.randomUUID() }
        }
}
