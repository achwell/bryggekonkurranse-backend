package no.bryggerkonkurranse.mapper

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.UUID

class JudgingWorkspaceMapperTest {
    @Test
    fun `maps judge assignments with review data and round information`() {
        val userId = UUID.randomUUID()
        val assignmentId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val user =
            mockk<User> {
                every { id } returns userId
                every { displayName } returns "Judge One"
            }
        val assignment =
            mockk<JudgingAssignment> {
                every { id } returns assignmentId
                every { judge } returns user
                every { score } returns 82
                every { feedback } returns "Balanced"
                every { sheet } returns null
                every { reviewDate } returns LocalDate.of(2026, 12, 10)
            }
        val roundInfo =
            JudgingWorkspaceMapper
                .roundInfo(
                    sites = listOf(JudgingSite(siteId, UUID.randomUUID(), 1, "Room A", listOf(userId))),
                    rounds = listOf(JudgingRound(roundId, siteId, JudgingStage.CATEGORY_FINAL, "Final", true, emptyList())),
                ).getValue(roundId)

        (val id, val judge, val ineligible, val review, val round) =
            JudgingWorkspaceMapper
                .organizerAssignment(assignment, roundInfo, ineligible = true, judgeNumber = 7)

        assertEquals(assignmentId, id)
        assertEquals("Judge One", judge.name)
        assertEquals(7, judge.judgeNumber)
        assertEquals(true, ineligible)
        assertEquals(82, review?.score)
        assertEquals("Balanced", review?.feedback)
        assertEquals(LocalDate.of(2026, 12, 10), review?.date)
        assertEquals("Room A", round?.siteName)
        assertEquals("Final", round?.name)
    }
}
