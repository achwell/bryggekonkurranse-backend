package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingProgressRepository(
    private val jdbc: JdbcTemplate,
) {
    fun readyForJudging(competitionId: UUID): Boolean =
        jdbc.queryForObject<Boolean>(
            """
            SELECT EXISTS (
                SELECT 1 FROM judging_rounds r
                JOIN judging_sites s ON s.id = r.site_id
                WHERE s.competition_id = ?
            ) AND NOT EXISTS (
                SELECT 1 FROM beer_entries e
                WHERE e.competition_id = ? AND NOT EXISTS (
                    SELECT 1 FROM judging_round_entries re
                    WHERE re.competition_id = e.competition_id AND re.entry_id = e.id
                )
            )
            """.trimIndent(),
            competitionId.toString(),
            competitionId.toString(),
        ) == true

    fun competitionsReadyForJudging(competitionIds: Set<UUID>): Set<UUID> {
        if (competitionIds.isEmpty()) return emptySet()
        val placeholders = competitionIds.joinToString(", ") { "?" }
        val parameters = competitionIds.map(UUID::toString).toTypedArray()
        return jdbc
            .query(
                """
                SELECT c.id
                FROM competitions c
                WHERE c.id IN ($placeholders)
                    AND EXISTS (
                        SELECT 1 FROM judging_rounds r
                        JOIN judging_sites s ON s.id = r.site_id
                        WHERE s.competition_id = c.id
                    )
                    AND NOT EXISTS (
                        SELECT 1 FROM beer_entries e
                        WHERE e.competition_id = c.id AND NOT EXISTS (
                            SELECT 1 FROM judging_round_entries re
                            WHERE re.competition_id = e.competition_id AND re.entry_id = e.id
                        )
                    )
                """.trimIndent(),
                { row, _ -> UUID.fromString(row.getString(1)) },
                *parameters,
            ).toSet()
    }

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
