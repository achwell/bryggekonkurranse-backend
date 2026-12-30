package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.startTestApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import java.util.UUID

class JudgingAssignmentRepositoryTest {
    @Test
    fun `finds judges assigned to open rounds for the requested site and competition`() {
        startTestApplication("judging-assignment-repository").use { context ->
            val jdbc = context.getBean(JdbcTemplate::class.java)
            jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE")
            jdbc.execute(
                "CREATE TABLE judging_rounds (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), site_id CHAR(36), stage VARCHAR(32), name VARCHAR(160), closed BOOLEAN, panel_managed BOOLEAN)",
            )

            val competitionId = UUID.randomUUID()
            val otherCompetitionId = UUID.randomUUID()
            val siteId = UUID.randomUUID()
            val otherSiteId = UUID.randomUUID()
            val openRoundId = UUID.randomUUID()
            val secondOpenRoundId = UUID.randomUUID()
            val closedRoundId = UUID.randomUUID()
            val otherSiteRoundId = UUID.randomUUID()
            val otherCompetitionRoundId = UUID.randomUUID()
            val firstJudgeId = UUID.randomUUID()
            val secondJudgeId = UUID.randomUUID()

            fun insertRound(
                id: UUID,
                competition: UUID,
                site: UUID,
                closed: Boolean,
            ) {
                jdbc.update(
                    "INSERT INTO judging_rounds (id, competition_id, site_id, stage, name, closed, panel_managed) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    id.toString(),
                    competition.toString(),
                    site.toString(),
                    "PRELIMINARY",
                    "Round",
                    closed,
                    false,
                )
            }

            fun insertAssignment(
                roundId: UUID,
                judgeId: UUID,
            ) {
                jdbc.update(
                    "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id) VALUES (?, ?, ?, ?)",
                    UUID.randomUUID().toString(),
                    UUID.randomUUID().toString(),
                    judgeId.toString(),
                    roundId.toString(),
                )
            }

            insertRound(openRoundId, competitionId, siteId, closed = false)
            insertRound(secondOpenRoundId, competitionId, siteId, closed = false)
            insertRound(closedRoundId, competitionId, siteId, closed = true)
            insertRound(otherSiteRoundId, competitionId, otherSiteId, closed = false)
            insertRound(otherCompetitionRoundId, otherCompetitionId, siteId, closed = false)
            insertAssignment(openRoundId, firstJudgeId)
            insertAssignment(secondOpenRoundId, firstJudgeId)
            insertAssignment(secondOpenRoundId, secondJudgeId)
            insertAssignment(closedRoundId, UUID.randomUUID())
            insertAssignment(otherSiteRoundId, UUID.randomUUID())
            insertAssignment(otherCompetitionRoundId, UUID.randomUUID())

            val repository = context.getBean(JudgingAssignmentRepository::class.java)
            assertEquals(
                setOf(firstJudgeId.toString(), secondJudgeId.toString()),
                repository.findJudgeIdsAssignedToOpenRounds(competitionId, siteId),
            )
            assertEquals(emptySet<String>(), repository.findJudgeIdsAssignedToOpenRounds(otherCompetitionId, otherSiteId))
        }
    }
}
