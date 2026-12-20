package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingRoundQueryRepository(
    private val jdbc: JdbcTemplate,
) {
    data class RoundPolicy(
        val closed: Boolean,
        val panelManaged: Boolean,
        val hasScoredAssignments: Boolean,
    )

    fun roundPolicy(
        competitionId: UUID,
        roundId: UUID,
    ): RoundPolicy? =
        jdbc
            .query(
                """
                SELECT r.closed, r.panel_managed,
                    EXISTS (
                        SELECT 1 FROM judging_assignments a
                        WHERE a.round_id = r.id AND a.score IS NOT NULL
                    ) AS has_scored_assignments
                FROM judging_rounds r
                WHERE r.competition_id = ? AND r.id = ?
                """.trimIndent(),
                { row, _ ->
                    RoundPolicy(
                        closed = row.getBoolean("closed"),
                        panelManaged = row.getBoolean("panel_managed"),
                        hasScoredAssignments = row.getBoolean("has_scored_assignments"),
                    )
                },
                competitionId.toString(),
                roundId.toString(),
            ).firstOrNull()

    fun judgesAssignedToOpenRounds(
        competitionId: UUID,
        siteId: UUID,
    ): Set<UUID> =
        jdbc
            .query(
                """
                SELECT DISTINCT a.judge_id
                FROM judging_rounds r
                JOIN judging_assignments a ON a.round_id = r.id
                WHERE r.competition_id = ? AND r.site_id = ? AND r.closed = FALSE
                """.trimIndent(),
                { row, _ -> UUID.fromString(row.getString("judge_id")) },
                competitionId.toString(),
                siteId.toString(),
            ).toSet()

    fun entryIsScheduled(entryId: UUID): Boolean =
        jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM judging_round_entries WHERE entry_id = ?)",
            Boolean::class.java,
            entryId.toString(),
        ) == true

}
