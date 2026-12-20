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
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundQueryRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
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
        val plan = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val panelRepository =
            mockk<JudgingPanelRepository>(relaxed = true) {
                every { sites(competitionId) } returns emptyList()
                every { ensureSiteForPanel(competitionId) } returns site
                every { panels(competitionId) } returns emptyList()
                every { insertPanel(competitionId, capture(panelSlot)) } just runs
            }
        val service = service(plan, panelRepository, judgeIds)

        val created = service.createPanel(competitionId, actorId, JudgingPanelWrite("Panel", judgeIds))

        assertEquals(site.id, created.siteId)
        assertEquals(site.id, panelSlot.captured.siteId)
        verify { panelRepository.updateSite(site.id, site.name, judgeIds.toSet()) }
        verify { panelRepository.insertPanel(competitionId, any()) }
    }

    @Test
    fun `updates panel name and members`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val panel = JudgingPanel(UUID.randomUUID(), siteId, "Old name", listOf(UUID.randomUUID(), UUID.randomUUID()))
        val judgeIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val updatedPanel = slot<JudgingPanel>()
        val plan = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val panelRepository =
            mockk<JudgingPanelRepository>(relaxed = true) {
                every { panelForUpdate(competitionId, panel.id, "New name") } returns
                    JudgingPanelRepository.PanelWithNameConflict(panel, nameTaken = false)
                every { site(competitionId, siteId) } returns JudgingSite(siteId, UUID.randomUUID(), 1, "Category", emptyList())
                every { updatePanel(capture(updatedPanel)) } just runs
            }
        val service = service(plan, panelRepository, judgeIds)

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
        (val id, val judgeIds) = JudgingPanel(UUID.randomUUID(), UUID.randomUUID(), "Panel", listOf(UUID.randomUUID(), UUID.randomUUID()))
        val plan = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val panelRepository =
            mockk<JudgingPanelRepository>(relaxed = true) {
                every { deletePanel(competitionId, id) } returns 1
            }
        val service = service(plan, panelRepository, judgeIds)

        service.deletePanel(competitionId, actorId, id)

        verify { panelRepository.deletePanel(competitionId, id) }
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
        val plan = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val users =
            mockk<UserRepository> {
                every { findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, any(), judgeIds.toSet()) } returns judges
            }
        val competitionAccess = mockk<CompetitionAccessService> {
            every { manageableCompetition(any(), any(), any()) } returns competitionWithOrganization()
        }
        val statusPolicy = mockk<CompetitionStatusPolicy>(relaxed = true)
        val service =
            JudgingPanelService(
                competitionAccess,
                statusPolicy,
                plan,
                mockk<JudgingRoundQueryRepository>(relaxed = true),
                mockk<JudgingRoundDetailsRepository>(relaxed = true),
                mockk<JudgingPanelRepository>(relaxed = true),
                mockk<CompetitionJudgeNumberRepository>(relaxed = true),
                mockk<BeerEntryRepository>(relaxed = true),
                mockk<JudgingAssignmentRepository>(relaxed = true),
                users,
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
        val plan = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val panelRepository =
            mockk<JudgingPanelRepository>(relaxed = true) {
                every { panelForUpdate(competitionId, panel.id, "Panel") } returns
                    JudgingPanelRepository.PanelWithNameConflict(panel, nameTaken = false)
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
        val competitionAccess = mockk<CompetitionAccessService> {
            every { manageableCompetition(any(), any(), any()) } returns competitionWithOrganization()
        }
        val statusPolicy = mockk<CompetitionStatusPolicy>(relaxed = true)
        val service =
            JudgingPanelService(
                competitionAccess,
                statusPolicy,
                plan,
                mockk<JudgingRoundQueryRepository>(relaxed = true),
                mockk<JudgingRoundDetailsRepository>(relaxed = true),
                panelRepository,
                mockk<CompetitionJudgeNumberRepository>(relaxed = true),
                mockk<BeerEntryRepository>(relaxed = true),
                mockk<JudgingAssignmentRepository>(relaxed = true),
                users,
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
        plan: JudgingRoundCommandRepository,
        panelRepository: JudgingPanelRepository,
        judgeIds: List<UUID>,
    ): JudgingPanelService {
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
        val competitionAccess = mockk<CompetitionAccessService> {
            every { manageableCompetition(any(), any(), any()) } returns competitionWithOrganization()
        }
        val statusPolicy = mockk<CompetitionStatusPolicy>(relaxed = true)
        return JudgingPanelService(
            competitionAccess,
            statusPolicy,
            plan,
            mockk<JudgingRoundQueryRepository>(relaxed = true),
            mockk<JudgingRoundDetailsRepository>(relaxed = true),
            panelRepository,
            mockk<CompetitionJudgeNumberRepository>(relaxed = true),
            mockk<BeerEntryRepository>(relaxed = true),
            mockk<JudgingAssignmentRepository>(relaxed = true),
            users,
        )
    }

    private fun competitionWithOrganization(): Competition =
        mockk {
            every { organization } returns mockk<Organization> { every { id } returns UUID.randomUUID() }
        }
}
