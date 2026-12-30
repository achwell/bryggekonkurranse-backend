package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgingPanelAssignmentServiceTest {
    @Test
    fun `assigns panel judges to round entries and registers judge numbers`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val panelId = UUID.randomUUID()
        val judgeIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val brewerId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val competition =
            mockk<Competition> {
                every { organization } returns mockk<Organization> { every { id } returns UUID.randomUUID() }
            }
        val round = JudgingRound(roundId, siteId, JudgingStage.OVERALL_FINAL, "Final", false, listOf(entryId))
        val panel = JudgingPanel(panelId, siteId, "Panel", judgeIds)
        val judges =
            judgeIds.map { judgeId ->
                mockk<User>().also { judge ->
                    every { judge.id } returns judgeId
                    every { judge.judgeActive } returns true
                }
            }
        val entry =
            mockk<BeerEntry> {
                every { id } returns entryId
                every { brewer } returns mockk<User> { every { id } returns brewerId }
                every { disqualificationComment } returns null
                every { catalogStyle } returns mockk(relaxed = true)
            }
        val rounds = mockk<JudgingRoundDetailsRepository> { every { round(competitionId, roundId) } returns round }
        val sites =
            mockk<JudgingSiteRepository> {
                every { site(competitionId, siteId) } returns JudgingSite(siteId, UUID.randomUUID(), 1, "Site", judgeIds)
            }
        val panels = mockk<JudgingPanelRepository> { every { panel(competitionId, panelId) } returns panel }
        val entries =
            mockk<BeerEntryRepository> { every { findAllByCompetitionIdOrderByNameAscIdAsc(competitionId) } returns listOf(entry) }
        val assignments = mockk<JudgingAssignmentRepository>(relaxed = true) { every { findAllByRoundId(roundId) } returns emptyList() }
        val users =
            mockk<UserRepository> {
                every { findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, any(), judgeIds.toSet()) } returns judges
            }
        val judgeNumbers = mockk<CompetitionJudgeNumberRepository>(relaxed = true)
        val roundCommands = mockk<JudgingRoundCommandRepository>(relaxed = true)
        val service = service(competition, rounds, sites, panels, entries, assignments, users, judgeNumbers, roundCommands)

        service.assignPanel(competitionId, actorId, roundId, panelId)

        val saved = slot<Iterable<no.bryggerkonkurranse.entity.JudgingAssignment>>()
        verify { assignments.saveAll(capture(saved)) }
        assertEquals(judgeIds.toSet(), saved.captured.map { it.judge.id }.toSet())
        assertEquals(setOf(entryId), saved.captured.map { it.entry.id }.toSet())
        verify { judgeNumbers.registerJudgeNumbers(competitionId, judgeIds) }
        verify { roundCommands.assignPanel(roundId, panel) }
    }

    @Test
    fun `rejects a panel judge who is the entry brewer`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val panelId = UUID.randomUUID()
        val judgeIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val entryId = UUID.randomUUID()
        val conflictedBrewerId = judgeIds.first()
        val competition =
            mockk<Competition> { every { organization } returns mockk<Organization> { every { id } returns UUID.randomUUID() } }
        val round = JudgingRound(roundId, siteId, JudgingStage.OVERALL_FINAL, "Final", false, listOf(entryId))
        val entry =
            mockk<BeerEntry> {
                every { id } returns entryId
                every { brewer } returns mockk<User> { every { id } returns conflictedBrewerId }
                every { disqualificationComment } returns null
                every { catalogStyle } returns mockk(relaxed = true)
            }
        val service =
            service(
                competition = competition,
                rounds = mockk { every { round(competitionId, roundId) } returns round },
                sites = mockk { every { site(competitionId, siteId) } returns JudgingSite(siteId, UUID.randomUUID(), 1, "Site", judgeIds) },
                panels = mockk { every { panel(competitionId, panelId) } returns JudgingPanel(panelId, siteId, "Panel", judgeIds) },
                entries = mockk { every { findAllByCompetitionIdOrderByNameAscIdAsc(competitionId) } returns listOf(entry) },
                assignments = mockk(relaxed = true) { every { findAllByRoundId(roundId) } returns emptyList() },
                users =
                    mockk {
                        every { findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, any(), judgeIds.toSet()) } returns
                            judgeIds.map { judgeId ->
                                mockk<User>().also { judge ->
                                    every { judge.id } returns judgeId
                                    every { judge.judgeActive } returns true
                                }
                            }
                    },
                judgeNumbers = mockk(relaxed = true),
                roundCommands = mockk(relaxed = true),
            )

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.assignPanel(competitionId, actorId, roundId, panelId)
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
    }

    private fun service(
        competition: Competition,
        rounds: JudgingRoundDetailsRepository,
        sites: JudgingSiteRepository,
        panels: JudgingPanelRepository,
        entries: BeerEntryRepository,
        assignments: JudgingAssignmentRepository,
        users: UserRepository,
        judgeNumbers: CompetitionJudgeNumberRepository,
        roundCommands: JudgingRoundCommandRepository,
    ) = JudgingPanelAssignmentService(
        competitionAccess = mockk { every { manageableCompetition(any(), any(), any()) } returns competition },
        statusPolicy = mockk(relaxed = true) { every { requireCompetitionStatus(any(), *anyVararg()) } returns competition },
        roundDetails = rounds,
        sites = sites,
        panels = panels,
        judgeNumbers = judgeNumbers,
        entries = entries,
        assignments = assignments,
        rounds = roundCommands,
        users = users,
    )
}
