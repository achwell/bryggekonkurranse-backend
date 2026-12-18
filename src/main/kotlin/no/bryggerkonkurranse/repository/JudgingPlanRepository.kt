package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingStage
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingPlanRepository(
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

    fun copySetup(
        sourceCompetitionId: UUID,
        targetCompetitionId: UUID,
    ) {
        val sourceSites =
            jdbc
                .query(
                    "SELECT id, version_id, category_number, name FROM judging_sites WHERE competition_id = ? ORDER BY id",
                    { row, _ ->
                        listOf(row.getString("id"), row.getString("version_id"), row.getInt("category_number"), row.getString("name"))
                    },
                    sourceCompetitionId.toString(),
                ).toList()
        val siteIds =
            sourceSites.associate { row ->
                val sourceId = UUID.fromString(row[0] as String)
                val targetId = UUID.randomUUID()
                jdbc.update(
                    "INSERT INTO judging_sites (id, competition_id, version_id, category_number, name) VALUES (?, ?, ?, ?, ?)",
                    targetId.toString(),
                    targetCompetitionId.toString(),
                    row[1],
                    row[2],
                    row[3],
                )
                sourceId to targetId
            }

        siteIds.forEach { [sourceId, targetId] ->
            jdbc.update(
                "INSERT INTO judging_site_judges (site_id, judge_id) SELECT ?, judge_id FROM judging_site_judges WHERE site_id = ?",
                targetId.toString(),
                sourceId.toString(),
            )
        }

        val sourcePanels =
            jdbc
                .query(
                    "SELECT id, site_id, name FROM judging_panels WHERE competition_id = ? ORDER BY id",
                    { row, _ -> listOf(row.getString("id"), row.getString("site_id"), row.getString("name")) },
                    sourceCompetitionId.toString(),
                ).toList()
        val panelIds =
            sourcePanels.associate { row ->
                val sourceId = UUID.fromString(row[0] as String)
                val targetId = UUID.randomUUID()
                val targetSiteId = (row[1])?.let { siteIds[UUID.fromString(it)] }
                jdbc.update(
                    "INSERT INTO judging_panels (id, competition_id, site_id, name) VALUES (?, ?, ?, ?)",
                    targetId.toString(),
                    targetCompetitionId.toString(),
                    targetSiteId?.toString(),
                    row[2],
                )
                sourceId to targetId
            }

        panelIds.forEach { [sourceId, targetId] ->
            jdbc.update(
                "INSERT INTO judging_panel_members (panel_id, judge_id, member_position) SELECT ?, judge_id, member_position FROM judging_panel_members WHERE panel_id = ?",
                targetId.toString(),
                sourceId.toString(),
            )
        }
    }

    fun judgeNumbers(competitionId: UUID): Map<UUID, Int> =
        jdbc
            .query(
                "SELECT judge_id, judge_number FROM competition_judge_numbers WHERE competition_id = ?",
                { row, _ -> UUID.fromString(row.getString("judge_id")) to row.getInt("judge_number") },
                competitionId.toString(),
            ).toMap()

    // Call with the competition locked. Keep numbers reserved even if assignments are removed.
    fun registerJudgeNumbers(
        competitionId: UUID,
        judgeIds: Collection<UUID>,
    ) {
        val existing = judgeNumbers(competitionId)
        val firstNumber = (existing.values.maxOrNull() ?: 0) + 1
        val additional = judgeIds.distinct().filterNot(existing::containsKey)
        if (additional.isNotEmpty()) {
            jdbc.batchUpdate(
                "INSERT INTO competition_judge_numbers (competition_id, judge_id, judge_number) VALUES (?, ?, ?)",
                additional.mapIndexed { index, judgeId ->
                    arrayOf<Any>(competitionId.toString(), judgeId.toString(), firstNumber + index)
                },
            )
        }
    }

    fun sites(
        competitionId: UUID,
        activeOnly: Boolean = false,
    ): List<JudgingSite> {
        val judges =
            jdbc
                .query(
                    """
                    SELECT sj.site_id, sj.judge_id
                    FROM judging_site_judges sj JOIN judging_sites s ON s.id = sj.site_id
                    WHERE s.competition_id = ?
                    """.trimIndent(),
                    { row, _ -> UUID.fromString(row.getString("site_id")) to UUID.fromString(row.getString("judge_id")) },
                    competitionId.toString(),
                ).groupBy({ it.first }, { it.second })
        return jdbc.query(
            """
            SELECT s.* FROM judging_sites s
            WHERE s.competition_id = ?
                AND (? = FALSE OR EXISTS (
                    SELECT 1 FROM beer_entries e
                    JOIN beer_styles bs ON bs.id = e.style_id
                    JOIN style_categories c ON c.id = bs.category_id
                    WHERE e.competition_id = s.competition_id
                        AND c.version_id = s.version_id AND c.category_number = s.category_number
                ))
            ORDER BY s.name, s.id
            """.trimIndent(),
            { row, _ ->
                val id = UUID.fromString(row.getString("id"))
                JudgingSite(
                    id = id,
                    versionId = UUID.fromString(row.getString("version_id")),
                    categoryNumber = row.getInt("category_number"),
                    name = row.getString("name"),
                    judgeIds = judges[id].orEmpty(),
                )
            },
            competitionId.toString(),
            activeOnly,
        )
    }

    fun panels(competitionId: UUID): List<JudgingPanel> {
        val members =
            jdbc
                .query(
                    """
                    SELECT m.panel_id, m.judge_id
                    FROM judging_panel_members m JOIN judging_panels p ON p.id = m.panel_id
                    WHERE p.competition_id = ?
                    ORDER BY m.panel_id, m.member_position
                    """.trimIndent(),
                    { row, _ -> UUID.fromString(row.getString("panel_id")) to UUID.fromString(row.getString("judge_id")) },
                    competitionId.toString(),
                ).groupBy({ it.first }, { it.second })
        return jdbc.query(
            "SELECT id, site_id, name FROM judging_panels WHERE competition_id = ? ORDER BY name, id",
            { row, _ ->
                val id = UUID.fromString(row.getString("id"))
                JudgingPanel(
                    id = id,
                    siteId = row.getString("site_id")?.let(UUID::fromString),
                    name = row.getString("name"),
                    judgeIds = members[id].orEmpty(),
                )
            },
            competitionId.toString(),
        )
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

    fun deletePanel(panelId: UUID) {
        jdbc.update("DELETE FROM judging_panels WHERE id = ?", panelId.toString())
    }

    fun rounds(competitionId: UUID): List<JudgingRound> {
        val entries =
            jdbc
                .query(
                    """
                    SELECT re.round_id, re.entry_id
                    FROM judging_round_entries re
                    JOIN judging_rounds r ON r.id = re.round_id
                    JOIN judging_sites s ON s.id = r.site_id
                    WHERE s.competition_id = ?
                    """.trimIndent(),
                    { row, _ -> UUID.fromString(row.getString("round_id")) to UUID.fromString(row.getString("entry_id")) },
                    competitionId.toString(),
                ).groupBy({ it.first }, { it.second })
        val panelMembers =
            jdbc
                .query(
                    """
                    SELECT m.round_id, m.judge_id
                    FROM judging_round_panel_members m
                    JOIN judging_rounds r ON r.id = m.round_id
                    JOIN judging_sites s ON s.id = r.site_id
                    WHERE s.competition_id = ?
                    ORDER BY m.round_id, m.member_position
                    """.trimIndent(),
                    { row, _ -> UUID.fromString(row.getString("round_id")) to UUID.fromString(row.getString("judge_id")) },
                    competitionId.toString(),
                ).groupBy({ it.first }, { it.second })
        return jdbc
            .query(
                """
                SELECT r.* FROM judging_rounds r JOIN judging_sites s ON s.id = r.site_id
                WHERE s.competition_id = ?
                ORDER BY r.name, r.id
                """.trimIndent(),
                { row, _ ->
                    val id = UUID.fromString(row.getString("id"))
                    JudgingRound(
                        id = id,
                        siteId = UUID.fromString(row.getString("site_id")),
                        stage = JudgingStage.valueOf(row.getString("stage")),
                        name = row.getString("name"),
                        closed = row.getBoolean("closed"),
                        entryIds = entries[id].orEmpty(),
                        panelJudgeIds = panelMembers[id].orEmpty(),
                        panelManaged = row.getBoolean("panel_managed"),
                        panelId = row.getString("panel_id")?.let(UUID::fromString),
                    )
                },
                competitionId.toString(),
            ).sortedBy { it.stage }
    }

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

    fun insertRound(round: JudgingRound) {
        val competitionId =
            jdbc.queryForObject<UUID>(
                "SELECT competition_id FROM judging_sites WHERE id = ?",
                round.siteId.toString(),
            )
        jdbc.update(
            "INSERT INTO judging_rounds (id, competition_id, site_id, stage, name, panel_managed) VALUES (?, ?, ?, ?, ?, ?)",
            round.id.toString(),
            competitionId.toString(),
            round.siteId.toString(),
            round.stage.name,
            round.name,
            round.panelManaged,
        )
        jdbc.batchUpdate(
            "INSERT INTO judging_round_entries (competition_id, round_id, entry_id) VALUES (?, ?, ?)",
            round.entryIds.map { arrayOf<Any>(competitionId.toString(), round.id.toString(), it.toString()) },
        )
    }

    fun assignPanel(
        roundId: UUID,
        panel: JudgingPanel,
    ) {
        jdbc.update(
            "UPDATE judging_rounds SET panel_id = ?, panel_managed = TRUE WHERE id = ?",
            panel.id.toString(),
            roundId.toString(),
        )
        jdbc.update("DELETE FROM judging_round_panel_members WHERE round_id = ?", roundId.toString())
        jdbc.batchUpdate(
            "INSERT INTO judging_round_panel_members (round_id, judge_id, member_position) VALUES (?, ?, ?)",
            panel.judgeIds.mapIndexed { index, id -> arrayOf<Any>(roundId.toString(), id.toString(), index + 1) },
        )
    }

    fun deleteRound(roundId: UUID) {
        jdbc.update("DELETE FROM judging_rounds WHERE id = ?", roundId.toString())
    }

    fun closeRound(roundId: UUID) {
        jdbc.update("UPDATE judging_rounds SET closed = TRUE WHERE id = ?", roundId.toString())
    }

    fun entryIsScheduled(entryId: UUID): Boolean =
        jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM judging_round_entries WHERE entry_id = ?)",
            Boolean::class.java,
            entryId.toString(),
        ) == true
}
