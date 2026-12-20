package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingSite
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

    fun sites(
        competitionId: UUID,
        activeOnly: Boolean = false,
    ): List<JudgingSite> {
        val rows = jdbc.query(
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
        )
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
        val rows = jdbc.query(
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
        )
        if (rows.isEmpty()) return null
        val [site, _] = rows.first()
        return site.copy(judgeIds = rows.mapNotNull { it.second })
    }

    fun hasSiteForVersionsAndIds(
        competitionId: UUID,
        versionIds: Set<UUID>,
        siteIds: Set<UUID>,
    ): Boolean {
        if (versionIds.isEmpty() || siteIds.isEmpty()) return false
        val versionPlaceholders = versionIds.joinToString(", ") { "?" }
        val sitePlaceholders = siteIds.joinToString(", ") { "?" }
        return jdbc.queryForObject<Boolean>(
            """
            SELECT EXISTS (
                SELECT 1 FROM judging_sites
                WHERE competition_id = ?
                    AND version_id IN ($versionPlaceholders)
                    AND id IN ($sitePlaceholders)
            )
            """.trimIndent(),
            *buildList {
                add(competitionId.toString())
                addAll(versionIds.map(UUID::toString))
                addAll(siteIds.map(UUID::toString))
            }.toTypedArray(),
        ) == true
    }

    fun panel(
        competitionId: UUID,
        panelId: UUID,
    ): JudgingPanel? {
        val rows = jdbc.query(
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
        )
        if (rows.isEmpty()) return null
        val [panel, _] = rows.first()
        return panel.copy(judgeIds = rows.mapNotNull { it.second })
    }

    fun panelForUpdate(
        competitionId: UUID,
        panelId: UUID,
        requestedName: String,
    ): PanelWithNameConflict? {
        val rows = jdbc.query(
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
        )
        if (rows.isEmpty()) return null
        val [panel, _] = rows.first()
        return PanelWithNameConflict(
            panel = panel.copy(judgeIds = rows.mapNotNull { it.second.first }),
            nameTaken = rows.first().second.second,
        )
    }

    fun panelNameTaken(competitionId: UUID, name: String): Boolean =
        jdbc.queryForObject<Boolean>(
            "SELECT EXISTS (SELECT 1 FROM judging_panels WHERE competition_id = ? AND LOWER(name) = LOWER(?))",
            competitionId.toString(),
            name,
        ) == true

    fun panels(competitionId: UUID): List<JudgingPanel> {
        val rows = jdbc.query(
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
        )
        return rows
            .groupBy { it.first.id }
            .values
            .map { panelRows -> panelRows.first().first.copy(judgeIds = panelRows.mapNotNull { it.second }) }
    }

    fun ensureSiteForPanel(competitionId: UUID): JudgingSite? {
        jdbc.update(
            """
            INSERT INTO judging_sites (id, competition_id, version_id, category_number, name)
            SELECT UUID(), c.competition_id, c.version_id, c.category_number, sc.name
            FROM competition_style_categories c
            JOIN style_categories sc ON sc.version_id = c.version_id AND sc.category_number = c.category_number
            WHERE c.competition_id = ?
                AND NOT EXISTS (SELECT 1 FROM judging_sites s WHERE s.competition_id = c.competition_id)
            ORDER BY c.version_id, c.category_number
            LIMIT 1
            """.trimIndent(),
            competitionId.toString(),
        )
        return sites(competitionId).firstOrNull()
    }

    fun insertPanel(
        competitionId: UUID,
        panel: JudgingPanel,
    ) {
        jdbc.update(
            "INSERT INTO judging_panels (id, competition_id, site_id, name) VALUES (?, ?, ?, ?)",
            panel.id.toString(),
            competitionId.toString(),
            panel.siteId.toString(),
            panel.name,
        )
        jdbc.batchUpdate(
            "INSERT INTO judging_panel_members (panel_id, judge_id, member_position) VALUES (?, ?, ?)",
            panel.judgeIds.mapIndexed { index, id -> arrayOf<Any>(panel.id.toString(), id.toString(), index + 1) },
        )
    }

    fun updatePanel(panel: JudgingPanel) {
        jdbc.update("UPDATE judging_panels SET name = ? WHERE id = ?", panel.name, panel.id.toString())
        jdbc.update("DELETE FROM judging_panel_members WHERE panel_id = ?", panel.id.toString())
        jdbc.batchUpdate(
            "INSERT INTO judging_panel_members (panel_id, judge_id, member_position) VALUES (?, ?, ?)",
            panel.judgeIds.mapIndexed { index, id -> arrayOf<Any>(panel.id.toString(), id.toString(), index + 1) },
        )
    }

    fun deletePanel(
        competitionId: UUID,
        panelId: UUID,
    ): Int = jdbc.update("DELETE FROM judging_panels WHERE competition_id = ? AND id = ?", competitionId.toString(), panelId.toString())

    fun syncSites(competitionId: UUID) {
        jdbc.update(
            """
            DELETE FROM judging_sites
            WHERE competition_id = ?
                AND NOT EXISTS (SELECT 1 FROM judging_rounds r WHERE r.site_id = judging_sites.id)
                AND NOT EXISTS (SELECT 1 FROM judging_panels p WHERE p.site_id = judging_sites.id)
                AND NOT EXISTS (
                    SELECT 1 FROM beer_entries e
                    JOIN beer_styles bs ON bs.id = e.style_id
                    JOIN style_categories c ON c.id = bs.category_id
                    WHERE e.competition_id = judging_sites.competition_id
                        AND c.version_id = judging_sites.version_id AND c.category_number = judging_sites.category_number
                )
            """.trimIndent(),
            competitionId.toString(),
        )
        jdbc.update(
            """
            INSERT INTO judging_sites (id, competition_id, version_id, category_number, name)
            SELECT UUID(), e.competition_id, c.version_id, c.category_number, c.name
            FROM beer_entries e
            JOIN beer_styles bs ON bs.id = e.style_id
            JOIN style_categories c ON c.id = bs.category_id
            LEFT JOIN judging_sites s ON s.competition_id = e.competition_id AND s.version_id = c.version_id
                AND s.category_number = c.category_number
            WHERE e.competition_id = ? AND s.id IS NULL
            GROUP BY e.competition_id, c.version_id, c.category_number, c.name
            """.trimIndent(),
            competitionId.toString(),
        )
    }

    fun updateSite(
        siteId: UUID,
        name: String,
        judges: Set<UUID>,
    ) {
        jdbc.update("UPDATE judging_sites SET name = ? WHERE id = ?", name, siteId.toString())
        jdbc.update("DELETE FROM judging_site_judges WHERE site_id = ?", siteId.toString())
        if (judges.isNotEmpty()) {
            jdbc.batchUpdate(
                "INSERT INTO judging_site_judges (site_id, judge_id) VALUES (?, ?)",
                judges.map { arrayOf<Any>(siteId.toString(), it.toString()) },
            )
        }
    }

}
