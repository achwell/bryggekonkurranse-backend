package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class JudgingWorkspaceAssemblerTest {
    @Test
    fun `keeps only inactive sites referenced by rounds as historical sites`() {
        val usedSite = site("Used site")
        val unusedSite = site("Unused site")
        val round = JudgingRound(UUID.randomUUID(), usedSite.id, JudgingStage.PRELIMINARY, "Round", true, emptyList())

        (val sites, val rounds, val historicalSites) = assemble(sites = listOf(usedSite, unusedSite), rounds = listOf(round))

        assertTrue(sites.isEmpty())
        assertEquals(listOf(usedSite), historicalSites)
        assertEquals(listOf(round), rounds)
    }

    @Test
    fun `filters inactive judges and disables disqualification once judging has started`() {
        val activeJudge = judge(active = true)
        val inactiveJudge = judge(active = false)
        val competition = Competition(organizer = null, name = "Competition", eventDate = null, description = null).apply {
            judgingStarted = true
        }

        (val judges, val disqualificationAllowed) = assemble(competition = competition, judges = listOf(activeJudge, inactiveJudge))

        assertEquals(listOf(checkNotNull(activeJudge.id)), judges.map { it.id })
        assertFalse(disqualificationAllowed)
    }

    private fun assemble(
        competition: Competition = Competition(organizer = null, name = "Competition", eventDate = null, description = null),
        sites: List<JudgingSite> = emptyList(),
        rounds: List<JudgingRound> = emptyList(),
        judges: List<User> = emptyList(),
    ) =
        JudgingWorkspaceAssembler.assemble(
            competition = competition,
            sites = sites,
            rounds = rounds,
            entries = emptyList(),
            judges = judges,
            assignments = emptyList(),
            judgeNumbers = emptyMap(),
            panels = emptyList(),
        )

    private fun site(name: String) = JudgingSite(UUID.randomUUID(), UUID.randomUUID(), 1, name, emptyList())

    private fun judge(active: Boolean): User =
        mockk {
            every { id } returns UUID.randomUUID()
            every { judgeActive } returns active
            every { displayName } returns "Judge"
        }
}
