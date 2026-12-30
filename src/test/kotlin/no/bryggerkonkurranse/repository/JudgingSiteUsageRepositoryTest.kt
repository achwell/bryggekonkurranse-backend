package no.bryggerkonkurranse.repository

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import java.util.UUID

class JudgingSiteUsageRepositoryTest {
    @Test
    fun `matches site usage by competition version and site ids`() {
        val database = EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(database)
            jdbc.execute("CREATE TABLE judging_sites (id CHAR(36), competition_id CHAR(36), version_id CHAR(36))")
            val competitionId = UUID.randomUUID()
            val otherCompetitionId = UUID.randomUUID()
            val versionId = UUID.randomUUID()
            val otherVersionId = UUID.randomUUID()
            val siteId = UUID.randomUUID()
            val otherSiteId = UUID.randomUUID()
            jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?)", siteId.toString(), competitionId.toString(), versionId.toString())
            jdbc
                .update(
                    "INSERT INTO judging_sites VALUES (?, ?, ?)",
                    otherSiteId.toString(),
                    competitionId.toString(),
                    otherVersionId.toString(),
                )
            jdbc
                .update(
                    "INSERT INTO judging_sites VALUES (?, ?, ?)",
                    siteId.toString(),
                    otherCompetitionId.toString(),
                    versionId.toString(),
                )
            val repository = JudgingSiteUsageRepository(jdbc)

            assertTrue(repository.hasSiteForVersionsAndIds(competitionId, setOf(versionId), setOf(siteId)))
            assertFalse(repository.hasSiteForVersionsAndIds(competitionId, setOf(otherVersionId), setOf(siteId)))
            assertFalse(repository.hasSiteForVersionsAndIds(competitionId, setOf(versionId), setOf(otherSiteId)))
            assertFalse(repository.hasSiteForVersionsAndIds(otherCompetitionId, setOf(versionId), setOf(otherSiteId)))
            assertFalse(repository.hasSiteForVersionsAndIds(competitionId, emptySet(), setOf(siteId)))
        } finally {
            database.shutdown()
        }
    }
}
