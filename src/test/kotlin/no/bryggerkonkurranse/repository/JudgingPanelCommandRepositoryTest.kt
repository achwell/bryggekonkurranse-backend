package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import java.util.UUID

class JudgingPanelCommandRepositoryTest {
    @Test
    fun `inserts updates and deletes panel membership in order`() {
        val database = EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(database)
            jdbc
                .execute(
                    "CREATE TABLE judging_panels (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), site_id CHAR(36), name VARCHAR(160))",
                )
            jdbc.execute("CREATE TABLE judging_panel_members (panel_id CHAR(36), judge_id CHAR(36), member_position INT)")

            val competitionId = UUID.randomUUID()
            val panelId = UUID.randomUUID()
            val firstSiteId = UUID.randomUUID()
            val secondSiteId = UUID.randomUUID()
            val firstJudgeId = UUID.randomUUID()
            val secondJudgeId = UUID.randomUUID()
            val repository = JudgingPanelCommandRepository(jdbc)
            val panel = JudgingPanel(panelId, firstSiteId, "Panel A", listOf(firstJudgeId, secondJudgeId))

            repository.insertPanel(competitionId, panel)

            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM judging_panels WHERE id = ?", Int::class.java, panelId.toString()))
            assertEquals(
                listOf(firstJudgeId.toString(), secondJudgeId.toString()),
                jdbc.queryForList(
                    "SELECT judge_id FROM judging_panel_members WHERE panel_id = ? ORDER BY member_position",
                    String::class.java,
                    panelId.toString(),
                ),
            )

            repository.updatePanel(panel.copy(siteId = secondSiteId, name = "Panel B", judgeIds = listOf(secondJudgeId, firstJudgeId)))

            assertEquals(
                "Panel B",
                jdbc.queryForObject("SELECT name FROM judging_panels WHERE id = ?", String::class.java, panelId.toString()),
            )
            assertEquals(
                secondSiteId.toString(),
                jdbc.queryForObject("SELECT site_id FROM judging_panels WHERE id = ?", String::class.java, panelId.toString())?.trim(),
            )
            assertEquals(
                listOf(secondJudgeId.toString(), firstJudgeId.toString()),
                jdbc.queryForList(
                    "SELECT judge_id FROM judging_panel_members WHERE panel_id = ? ORDER BY member_position",
                    String::class.java,
                    panelId.toString(),
                ),
            )

            assertEquals(1, repository.deletePanel(competitionId, panelId))
            assertEquals(
                0,
                jdbc.queryForObject("SELECT COUNT(*) FROM judging_panel_members WHERE panel_id = ?", Int::class.java, panelId.toString()),
            )
        } finally {
            database.shutdown()
        }
    }
}
