package no.bryggerkonkurranse.repository

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import java.util.UUID

class JudgingProgressRepositoryTest {
    private val jdbc =
        JdbcTemplate(DriverManagerDataSource("jdbc:h2:mem:judging-progress-${UUID.randomUUID()};DB_CLOSE_DELAY=-1", "sa", ""))
    private val repository = JudgingProgressRepository(jdbc)

    @BeforeEach
    fun createTables() {
        jdbc.execute("CREATE TABLE competitions (id CHAR(36) PRIMARY KEY)")
        jdbc.execute("CREATE TABLE judging_sites (id CHAR(36) PRIMARY KEY, competition_id CHAR(36))")
        jdbc.execute("CREATE TABLE judging_rounds (id CHAR(36) PRIMARY KEY, site_id CHAR(36))")
        jdbc.execute("CREATE TABLE beer_entries (id CHAR(36) PRIMARY KEY, competition_id CHAR(36))")
        jdbc.execute("CREATE TABLE judging_round_entries (competition_id CHAR(36), entry_id CHAR(36))")
    }

    @Test
    fun `requires a flight and every entry to be scheduled`() {
        val withoutFlights = UUID.randomUUID()
        val ready = UUID.randomUUID()
        jdbc.update("INSERT INTO competitions (id) VALUES (?), (?)", withoutFlights.toString(), ready.toString())
        assertFalse(repository.readyForJudging(withoutFlights))

        val siteId = UUID.randomUUID()
        jdbc.update("INSERT INTO judging_sites (id, competition_id) VALUES (?, ?)", siteId.toString(), ready.toString())
        jdbc.update("INSERT INTO judging_rounds (id, site_id) VALUES (?, ?)", UUID.randomUUID().toString(), siteId.toString())
        val placedEntryId = UUID.randomUUID()
        val unplacedEntryId = UUID.randomUUID()
        jdbc
            .update(
                "INSERT INTO beer_entries (id, competition_id) VALUES (?, ?), (?, ?)",
                placedEntryId.toString(),
                ready.toString(),
                unplacedEntryId.toString(),
                ready.toString(),
            )
        jdbc
            .update(
                "INSERT INTO judging_round_entries (competition_id, entry_id) VALUES (?, ?)",
                ready.toString(),
                placedEntryId.toString(),
            )

        assertFalse(repository.readyForJudging(ready))
        assertEquals(emptySet<UUID>(), repository.competitionsReadyForJudging(setOf(withoutFlights)))

        jdbc
            .update(
                "INSERT INTO judging_round_entries (competition_id, entry_id) VALUES (?, ?)",
                ready.toString(),
                unplacedEntryId.toString(),
            )

        assertTrue(repository.readyForJudging(ready))
        assertEquals(setOf(ready), repository.competitionsReadyForJudging(setOf(withoutFlights, ready)))
    }
}
