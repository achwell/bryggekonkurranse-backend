package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingRoundInfo
import no.bryggerkonkurranse.model.JudgingStage
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingRoundInfoRepository(
    private val jdbc: JdbcTemplate,
) {
    fun roundInfos(
        competitionId: UUID,
        roundIds: Set<UUID>,
    ): Map<UUID, JudgingRoundInfo> {
        if (roundIds.isEmpty()) return emptyMap()
        val placeholders = roundIds.joinToString(", ") { "?" }
        return jdbc
            .query(
                """
                SELECT r.id, r.name, r.stage, r.closed, s.name AS site_name
                FROM judging_rounds r
                JOIN judging_sites s ON s.id = r.site_id
                WHERE s.competition_id = ? AND r.id IN ($placeholders)
                """.trimIndent(),
                { row, _ ->
                    val id = UUID.fromString(row.getString("id"))
                    id to row.toRoundInfo(id)
                },
                *(listOf(competitionId.toString()) + roundIds.map(UUID::toString)).toTypedArray(),
            ).toMap()
    }

    fun roundInfo(
        competitionId: UUID,
        roundId: UUID,
    ): JudgingRoundInfo? = roundInfos(competitionId, setOf(roundId))[roundId]

    private fun java.sql.ResultSet.toRoundInfo(id: UUID) =
        JudgingRoundInfo(
            id = id,
            name = getString("name"),
            siteName = getString("site_name"),
            stage = JudgingStage.valueOf(getString("stage")),
            closed = getBoolean("closed"),
        )
}
