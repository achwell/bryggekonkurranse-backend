package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingSite
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingSiteRepository(
    private val jdbc: JdbcTemplate,
) {
    fun sites(
        competitionId: UUID,
        activeOnly: Boolean = false,
    ): List<JudgingSite> {
        val rows =
            jdbc
                .query(
                    """
                    SELECT s.*, sj.judge_id FROM judging_sites s
                    LEFT JOIN judging_site_judges sj ON sj.site_id = s.id
                    WHERE s.competition_id = ?
                        AND (? = FALSE OR EXISTS (
                            SELECT 1 FROM beer_entries e
                            JOIN beer_styles bs ON bs.id = e.style_id
                            JOIN style_categories c ON c.id = bs.category_id
                            WHERE e.competition_id = s.competition_id
                                AND c.version_id = s.version_id AND c.category_number = s.category_number
                        ))
                    ORDER BY s.name, s.id, sj.judge_id
                    """.trimIndent(),
                    { row, _ ->
                        val id = UUID.fromString(row.getString("id"))
                        JudgingSite(
                            id = id,
                            versionId = UUID.fromString(row.getString("version_id")),
                            categoryNumber = row.getInt("category_number"),
                            name = row.getString("name"),
                            judgeIds = emptyList(),
                        ) to row.getString("judge_id")?.let(UUID::fromString)
                    },
                    competitionId.toString(),
                    activeOnly,
                ).toList()
        return rows
            .groupBy { it.first.id }
            .values
            .map { siteRows -> siteRows.first().first.copy(judgeIds = siteRows.mapNotNull { it.second }) }
    }

    fun site(
        competitionId: UUID,
        siteId: UUID,
        activeOnly: Boolean = false,
    ): JudgingSite? {
        val rows =
            jdbc
                .query(
                    """
                    SELECT s.*, sj.judge_id FROM judging_sites s
                    LEFT JOIN judging_site_judges sj ON sj.site_id = s.id
                    WHERE s.competition_id = ? AND s.id = ?
                        AND (? = FALSE OR EXISTS (
                            SELECT 1 FROM beer_entries e
                            JOIN beer_styles bs ON bs.id = e.style_id
                            JOIN style_categories c ON c.id = bs.category_id
                            WHERE e.competition_id = s.competition_id
                                AND c.version_id = s.version_id AND c.category_number = s.category_number
                        ))
                    ORDER BY sj.judge_id
                    """.trimIndent(),
                    { row, _ ->
                        JudgingSite(
                            id = UUID.fromString(row.getString("id")),
                            versionId = UUID.fromString(row.getString("version_id")),
                            categoryNumber = row.getInt("category_number"),
                            name = row.getString("name"),
                            judgeIds = emptyList(),
                        ) to row.getString("judge_id")?.let(UUID::fromString)
                    },
                    competitionId.toString(),
                    siteId.toString(),
                    activeOnly,
                ).toList()
        if (rows.isEmpty()) return null
        val [site, _] = rows.first()
        return site.copy(judgeIds = rows.mapNotNull { it.second })
    }
}
