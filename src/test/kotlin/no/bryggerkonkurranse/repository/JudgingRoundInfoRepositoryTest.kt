package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import java.util.UUID

class JudgingRoundInfoRepositoryTest {
    @Test
    fun `loads round information and policy from the requested competition`() {
        val database = EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(database)
            jdbc.execute("CREATE TABLE judging_sites (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), name VARCHAR(160))")
            jdbc
                .execute(
                    "CREATE TABLE judging_rounds (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), site_id CHAR(36), stage VARCHAR(32), name VARCHAR(160), closed BOOLEAN, panel_managed BOOLEAN)",
                )
            jdbc.execute("CREATE TABLE judging_assignments (id CHAR(36) PRIMARY KEY, round_id CHAR(36), score INT)")

            val competitionId = UUID.randomUUID()
            val otherCompetitionId = UUID.randomUUID()
            val siteId = UUID.randomUUID()
            val otherSiteId = UUID.randomUUID()
            val roundId = UUID.randomUUID()
            val otherRoundId = UUID.randomUUID()
            jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?)", siteId.toString(), competitionId.toString(), "Site A")
            jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?)", otherSiteId.toString(), otherCompetitionId.toString(), "Other site")
            jdbc.update(
                "INSERT INTO judging_rounds VALUES (?, ?, ?, ?, ?, ?, ?)",
                roundId.toString(),
                competitionId.toString(),
                siteId.toString(),
                JudgingStage.CATEGORY_FINAL.name,
                "Final",
                false,
                true,
            )
            jdbc.update(
                "INSERT INTO judging_rounds VALUES (?, ?, ?, ?, ?, ?, ?)",
                otherRoundId.toString(),
                otherCompetitionId.toString(),
                otherSiteId.toString(),
                JudgingStage.PRELIMINARY.name,
                "Other",
                false,
                false,
            )
            jdbc.update("INSERT INTO judging_assignments VALUES (?, ?, ?)", UUID.randomUUID().toString(), roundId.toString(), 42)

            val repository = JudgingRoundInfoRepository(jdbc)
            val info = repository.roundInfo(competitionId, roundId)
            assertNotNull(info)
            assertEquals("Final", info?.name)
            assertEquals("Site A", info?.siteName)
            assertEquals(JudgingStage.CATEGORY_FINAL, info?.stage)
            assertEquals(false, info?.closed)
            assertEquals(mapOf(roundId to info), repository.roundInfos(competitionId, setOf(roundId, otherRoundId)))

            val policy = repository.roundPolicy(competitionId, roundId)
            assertEquals(false, policy?.closed)
            assertEquals(true, policy?.panelManaged)
            assertEquals(true, policy?.hasScoredAssignments)
            assertNull(repository.roundPolicy(otherCompetitionId, roundId))
        } finally {
            database.shutdown()
        }
    }
}
