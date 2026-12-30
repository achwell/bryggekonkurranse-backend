package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingPanelRepository(
    private val jdbc: JdbcTemplate,
) {
    data class PanelWithNameConflict(
        val panel: JudgingPanel,
        val nameTaken: Boolean,
    )

    fun panel(
        competitionId: UUID,
        panelId: UUID,
    ): JudgingPanel? {
        val rows =
            jdbc
                .query(
                    """
                    SELECT p.id, p.site_id, p.name, m.judge_id
                    FROM judging_panels p
                    LEFT JOIN judging_panel_members m ON m.panel_id = p.id
                    WHERE p.competition_id = ? AND p.id = ?
                    ORDER BY m.member_position
                    """.trimIndent(),
                    { row, _ ->
                        JudgingPanel(
                            id = UUID.fromString(row.getString("id")),
                            siteId = row.getString("site_id")?.let(UUID::fromString),
                            name = row.getString("name"),
                            judgeIds = emptyList(),
                        ) to row.getString("judge_id")?.let(UUID::fromString)
                    },
                    competitionId.toString(),
                    panelId.toString(),
                ).toList()
        if (rows.isEmpty()) return null
        val [panel, _] = rows.first()
        return panel.copy(judgeIds = rows.mapNotNull { it.second })
    }

    fun panelForUpdate(
        competitionId: UUID,
        panelId: UUID,
        requestedName: String,
    ): PanelWithNameConflict? {
        val rows =
            jdbc
                .query(
                    """
                    SELECT p.id, p.site_id, p.name, m.judge_id,
                        EXISTS (
                            SELECT 1 FROM judging_panels other
                            WHERE other.competition_id = p.competition_id AND other.id <> p.id
                                AND LOWER(other.name) = LOWER(?)
                        ) AS name_taken
                    FROM judging_panels p
                    LEFT JOIN judging_panel_members m ON m.panel_id = p.id
                    WHERE p.competition_id = ? AND p.id = ?
                    ORDER BY m.member_position
                    """.trimIndent(),
                    { row, _ ->
                        JudgingPanel(
                            id = UUID.fromString(row.getString("id")),
                            siteId = row.getString("site_id")?.let(UUID::fromString),
                            name = row.getString("name"),
                            judgeIds = emptyList(),
                        ) to (row.getString("judge_id")?.let(UUID::fromString) to row.getBoolean("name_taken"))
                    },
                    requestedName,
                    competitionId.toString(),
                    panelId.toString(),
                ).toList()
        if (rows.isEmpty()) return null
        val [panel, _] = rows.first()
        return PanelWithNameConflict(
            panel = panel.copy(judgeIds = rows.mapNotNull { it.second.first }),
            nameTaken = rows.first().second.second,
        )
    }

    fun panelNameTaken(
        competitionId: UUID,
        name: String,
    ): Boolean =
        jdbc.queryForObject<Boolean>(
            "SELECT EXISTS (SELECT 1 FROM judging_panels WHERE competition_id = ? AND LOWER(name) = LOWER(?))",
            competitionId.toString(),
            name,
        ) == true

    fun panels(competitionId: UUID): List<JudgingPanel> {
        val rows =
            jdbc
                .query(
                    """
                    SELECT p.id, p.site_id, p.name, m.judge_id
                    FROM judging_panels p
                    LEFT JOIN judging_panel_members m ON m.panel_id = p.id
                    WHERE p.competition_id = ?
                    ORDER BY p.name, p.id, m.member_position
                    """.trimIndent(),
                    { row, _ ->
                        val id = UUID.fromString(row.getString("id"))
                        JudgingPanel(
                            id = id,
                            siteId = row.getString("site_id")?.let(UUID::fromString),
                            name = row.getString("name"),
                            judgeIds = emptyList(),
                        ) to row.getString("judge_id")?.let(UUID::fromString)
                    },
                    competitionId.toString(),
                ).toList()
        return rows
            .groupBy { it.first.id }
            .values
            .map { panelRows -> panelRows.first().first.copy(judgeIds = panelRows.mapNotNull { it.second }) }
    }
}
