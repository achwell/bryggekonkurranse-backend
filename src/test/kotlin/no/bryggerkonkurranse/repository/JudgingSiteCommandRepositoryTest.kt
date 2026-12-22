package no.bryggerkonkurranse.repository

import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import java.util.UUID

class JudgingSiteCommandRepositoryTest {
    @Test
    fun `updates site name and replaces assigned judges`() {
        val jdbc = mockk<JdbcTemplate>(relaxed = true)
        val repository = JudgingSiteCommandRepository(jdbc, mockk())
        val siteId = UUID.randomUUID()
        val judgeIds = setOf(UUID.randomUUID(), UUID.randomUUID())
        val batch = slot<List<Array<Any>>>()

        repository.updateSite(siteId, "New name", judgeIds)

        verify { jdbc.update("UPDATE judging_sites SET name = ? WHERE id = ?", "New name", siteId.toString()) }
        verify { jdbc.update("DELETE FROM judging_site_judges WHERE site_id = ?", siteId.toString()) }
        verify {
            jdbc.batchUpdate(
                "INSERT INTO judging_site_judges (site_id, judge_id) VALUES (?, ?)",
                capture(batch),
            )
        }
        assertEquals(judgeIds.size, batch.captured.size)
        assertEquals(judgeIds.map(UUID::toString).toSet(), batch.captured.map { it[1] }.toSet())
        assert(batch.captured.all { it[0] == siteId.toString() })
    }
}
