package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingProgressRepository(
    private val jdbc: JdbcTemplate,
) {
    fun hasJudgingBeenDone(competitionId: UUID): Boolean =
        jdbc.queryForObject<Boolean>(
            """
            SELECT EXISTS (
                SELECT 1 FROM judging_assignments a
                JOIN beer_entries e ON e.id = a.entry_id
                WHERE e.competition_id = ? AND a.score IS NOT NULL
            )
            """.trimIndent(),
            competitionId.toString(),
        ) == true

    fun competitionsWithJudgingDone(competitionIds: Set<UUID>): Set<UUID> {
        if (competitionIds.isEmpty()) return emptySet()
        val placeholders = competitionIds.joinToString(", ") { "?" }
        val parameters = competitionIds.map(UUID::toString).toTypedArray()
        return jdbc
            .query(
                """
                SELECT DISTINCT e.competition_id
                FROM judging_assignments a JOIN beer_entries e ON e.id = a.entry_id
                WHERE e.competition_id IN ($placeholders) AND a.score IS NOT NULL
                """.trimIndent(),
                { row, _ -> UUID.fromString(row.getString(1)) },
                *parameters,
            ).toSet()
    }
}
