package no.bryggerkonkurranse.repository

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import java.util.UUID

class JudgingPlanCopyRepositoryTest {
    @Test
    fun `copies sites judges panels and panel members to new ids`() {
        val database = EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(database)
            jdbc
                .execute(
                    "CREATE TABLE judging_sites (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), version_id CHAR(36), category_number INT, name VARCHAR(160))",
                )
            jdbc.execute("CREATE TABLE judging_site_judges (site_id CHAR(36), judge_id CHAR(36))")
            jdbc
                .execute(
                    "CREATE TABLE judging_panels (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), site_id CHAR(36), name VARCHAR(160))",
                )
            jdbc.execute("CREATE TABLE judging_panel_members (panel_id CHAR(36), judge_id CHAR(36), member_position INT)")

            val sourceCompetitionId = UUID.randomUUID()
            val targetCompetitionId = UUID.randomUUID()
            val firstSiteId = UUID.randomUUID()
            val secondSiteId = UUID.randomUUID()
            val versionId = UUID.randomUUID()
            val firstJudgeId = UUID.randomUUID()
            val secondJudgeId = UUID.randomUUID()
            val thirdJudgeId = UUID.randomUUID()
            val firstPanelId = UUID.randomUUID()
            val secondPanelId = UUID.randomUUID()

            jdbc
                .update(
                    "INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)",
                    firstSiteId.toString(),
                    sourceCompetitionId.toString(),
                    versionId.toString(),
                    4,
                    "Category 4",
                )
            jdbc
                .update(
                    "INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)",
                    secondSiteId.toString(),
                    sourceCompetitionId.toString(),
                    versionId.toString(),
                    7,
                    "Category 7",
                )
            jdbc
                .update(
                    "INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID().toString(),
                    UUID.randomUUID().toString(),
                    versionId.toString(),
                    9,
                    "Other competition",
                )
            jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", firstSiteId.toString(), firstJudgeId.toString())
            jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", firstSiteId.toString(), secondJudgeId.toString())
            jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", secondSiteId.toString(), thirdJudgeId.toString())
            jdbc
                .update(
                    "INSERT INTO judging_panels VALUES (?, ?, ?, ?)",
                    firstPanelId.toString(),
                    sourceCompetitionId.toString(),
                    firstSiteId.toString(),
                    "Panel A",
                )
            jdbc
                .update(
                    "INSERT INTO judging_panels VALUES (?, ?, ?, ?)",
                    secondPanelId.toString(),
                    sourceCompetitionId.toString(),
                    null,
                    "Panel B",
                )
            jdbc
                .update(
                    "INSERT INTO judging_panels VALUES (?, ?, ?, ?)",
                    UUID.randomUUID().toString(),
                    UUID.randomUUID().toString(),
                    null,
                    "Other competition",
                )
            jdbc.update("INSERT INTO judging_panel_members VALUES (?, ?, ?)", firstPanelId.toString(), firstJudgeId.toString(), 0)
            jdbc.update("INSERT INTO judging_panel_members VALUES (?, ?, ?)", firstPanelId.toString(), secondJudgeId.toString(), 1)
            jdbc.update("INSERT INTO judging_panel_members VALUES (?, ?, ?)", secondPanelId.toString(), thirdJudgeId.toString(), 0)

            JudgingPlanCopyRepository(jdbc).copySetup(sourceCompetitionId, targetCompetitionId)

            val copiedSites =
                jdbc
                    .queryForList(
                        "SELECT id, version_id, category_number, name FROM judging_sites WHERE competition_id = ?",
                        targetCompetitionId.toString(),
                    )
            assertEquals(2, copiedSites.size)
            val copiedSiteByCategory = copiedSites.associateBy { it.getValue("category_number") as Int }
            val copiedFirstSiteId = copiedSiteByCategory.getValue(4).getValue("id") as String
            val copiedSecondSiteId = copiedSiteByCategory.getValue(7).getValue("id") as String
            assertNotEquals(firstSiteId.toString(), copiedFirstSiteId)
            assertEquals(
                versionId.toString(),
                copiedSiteByCategory
                    .getValue(4)
                    .getValue("version_id")
                    .toString()
                    .trim(),
            )
            assertEquals("Category 4", copiedSiteByCategory.getValue(4).getValue("name"))

            assertEquals(
                setOf(firstJudgeId.toString(), secondJudgeId.toString()),
                jdbc
                    .queryForList("SELECT judge_id FROM judging_site_judges WHERE site_id = ?", String::class.java, copiedFirstSiteId)
                    .toSet(),
            )
            assertEquals(
                setOf(thirdJudgeId.toString()),
                jdbc
                    .queryForList("SELECT judge_id FROM judging_site_judges WHERE site_id = ?", String::class.java, copiedSecondSiteId)
                    .toSet(),
            )

            val copiedPanels =
                jdbc.queryForList("SELECT id, site_id, name FROM judging_panels WHERE competition_id = ?", targetCompetitionId.toString())
            assertEquals(2, copiedPanels.size)
            val copiedPanelByName = copiedPanels.associateBy { it.getValue("name") as String }
            val copiedFirstPanelId = copiedPanelByName.getValue("Panel A").getValue("id") as String
            val copiedSecondPanelId = copiedPanelByName.getValue("Panel B").getValue("id") as String
            assertNotEquals(firstPanelId.toString(), copiedFirstPanelId)
            assertEquals(
                copiedFirstSiteId,
                copiedPanelByName
                    .getValue("Panel A")
                    .getValue("site_id")
                    .toString()
                    .trim(),
            )
            assertEquals(null, copiedPanelByName.getValue("Panel B").getValue("site_id"))
            assertEquals(
                listOf(firstJudgeId.toString(), secondJudgeId.toString()),
                jdbc
                    .queryForList(
                        "SELECT judge_id FROM judging_panel_members WHERE panel_id = ? ORDER BY member_position",
                        String::class.java,
                        copiedFirstPanelId,
                    ),
            )
            assertEquals(
                listOf(thirdJudgeId.toString()),
                jdbc
                    .queryForList(
                        "SELECT judge_id FROM judging_panel_members WHERE panel_id = ? ORDER BY member_position",
                        String::class.java,
                        copiedSecondPanelId,
                    ),
            )
        } finally {
            database.shutdown()
        }
    }
}
