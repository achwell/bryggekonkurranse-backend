package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundInfo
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
    data class RoundWithSiteName(
        val round: JudgingRound,
        val siteName: String,
    )

    data class PanelWithNameConflict(
        val panel: JudgingPanel,
        val nameTaken: Boolean,
    )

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

    fun judgeHasConflictOfInterest(
        competitionId: UUID,
        roundId: UUID,
        entryId: UUID,
        judgeId: UUID,
    ): Boolean =
        jdbc.queryForObject<Boolean>(
            """
            SELECT EXISTS (
                SELECT 1
                FROM beer_entries brewer_entry
                JOIN beer_styles brewer_style ON brewer_style.id = brewer_entry.style_id
                JOIN style_categories brewer_category ON brewer_category.id = brewer_style.category_id
                WHERE brewer_entry.competition_id = ? AND brewer_entry.brewer_id = ?
                    AND (
                        EXISTS (
                            SELECT 1
                            FROM judging_rounds r
                            JOIN beer_entries target_entry ON target_entry.id = ?
                            JOIN beer_styles target_style ON target_style.id = target_entry.style_id
                            JOIN style_categories target_category ON target_category.id = target_style.category_id
                            WHERE r.id = ? AND r.stage <> 'OVERALL_FINAL'
                                AND target_category.version_id = brewer_category.version_id
                                AND target_category.category_number = brewer_category.category_number
                        )
                        OR EXISTS (
                            SELECT 1
                            FROM judging_rounds r
                            JOIN judging_round_entries re ON re.round_id = r.id
                            JOIN beer_entries overall_entry ON overall_entry.id = re.entry_id
                            JOIN beer_styles overall_style ON overall_style.id = overall_entry.style_id
                            JOIN style_categories overall_category ON overall_category.id = overall_style.category_id
                            WHERE r.id = ? AND r.stage = 'OVERALL_FINAL'
                                AND overall_category.version_id = brewer_category.version_id
                                AND overall_category.category_number = brewer_category.category_number
                        )
                    )
            )
            """.trimIndent(),
            competitionId.toString(),
            judgeId.toString(),
            entryId.toString(),
            roundId.toString(),
            roundId.toString(),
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

    fun judgeNumber(
        competitionId: UUID,
        judgeId: UUID,
    ): Int? = judgeNumbersFor(competitionId, setOf(judgeId))[judgeId]

    fun judgeNumbersFor(
        competitionId: UUID,
        judgeIds: Set<UUID>,
    ): Map<UUID, Int> {
        if (judgeIds.isEmpty()) return emptyMap()
        val placeholders = judgeIds.joinToString(", ") { "?" }
        return jdbc
            .query(
                "SELECT judge_id, judge_number FROM competition_judge_numbers WHERE competition_id = ? AND judge_id IN ($placeholders)",
                { row, _ -> UUID.fromString(row.getString("judge_id")) to row.getInt("judge_number") },
                *(listOf(competitionId.toString()) + judgeIds.map(UUID::toString)).toTypedArray(),
            ).toMap()
    }

    // Call with the competition locked. Keep numbers reserved even if assignments are removed.
    fun registerJudgeNumbers(
        competitionId: UUID,
        judgeIds: Collection<UUID>,
    ): Map<UUID, Int> {
        val requestedJudgeIds = judgeIds.distinct()
        if (requestedJudgeIds.isEmpty()) return judgeNumbers(competitionId)
        val placeholders = requestedJudgeIds.joinToString(", ") { "?" }
        val rows =
            jdbc.query(
                """
                SELECT judge_id, judge_number
                FROM competition_judge_numbers
                WHERE competition_id = ? AND judge_id IN ($placeholders)
                UNION ALL
                SELECT CAST(NULL AS CHAR(36)), COALESCE(MAX(judge_number), 0)
                FROM competition_judge_numbers
                WHERE competition_id = ?
                """.trimIndent(),
                { row, _ -> row.getString("judge_id")?.let(UUID::fromString) to row.getInt("judge_number") },
                *(listOf(competitionId.toString()) + requestedJudgeIds.map(UUID::toString) + competitionId.toString()).toTypedArray(),
            )
        val existing = rows.mapNotNull { [judgeId, number] -> judgeId?.let { it to number } }.toMap()
        val firstNumber = (rows.first { it.first == null }.second) + 1
        val additional = requestedJudgeIds.filterNot(existing::containsKey)
        if (additional.isNotEmpty()) {
            jdbc.batchUpdate(
                "INSERT INTO competition_judge_numbers (competition_id, judge_id, judge_number) VALUES (?, ?, ?)",
                additional.mapIndexed { index, judgeId ->
                    arrayOf<Any>(competitionId.toString(), judgeId.toString(), firstNumber + index)
                },
            )
        }
        return existing + additional.mapIndexed { index, judgeId -> judgeId to (firstNumber + index) }
    }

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
            *(listOf(competitionId.toString()) + versionIds.map(UUID::toString) + siteIds.map(UUID::toString)).toTypedArray(),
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

    fun rounds(
        competitionId: UUID,
        includePanelMembers: Boolean = true,
    ): List<JudgingRound> = roundDetails(competitionId, includePanelMembers).map { it.round }

    fun roundsWithSiteNames(competitionId: UUID): List<RoundWithSiteName> = roundDetails(competitionId, includePanelMembers = false)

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
                    id to JudgingRoundInfo(
                        id = id,
                        name = row.getString("name"),
                        siteName = row.getString("site_name"),
                        stage = JudgingStage.valueOf(row.getString("stage")),
                        closed = row.getBoolean("closed"),
                    )
                },
                *(listOf(competitionId.toString()) + roundIds.map(UUID::toString)).toTypedArray(),
            ).toMap()
    }

    fun round(
        competitionId: UUID,
        roundId: UUID,
        includePanelMembers: Boolean = false,
    ): JudgingRound? = roundDetails(competitionId, includePanelMembers, roundId).firstOrNull()?.round

    fun roundInfo(
        competitionId: UUID,
        roundId: UUID,
    ): JudgingRoundInfo? =
        jdbc
            .query(
                """
                SELECT r.id, r.name, r.stage, r.closed, s.name AS site_name
                FROM judging_rounds r
                JOIN judging_sites s ON s.id = r.site_id
                WHERE s.competition_id = ? AND r.id = ?
                """.trimIndent(),
                { row, _ ->
                    JudgingRoundInfo(
                        id = UUID.fromString(row.getString("id")),
                        name = row.getString("name"),
                        siteName = row.getString("site_name"),
                        stage = JudgingStage.valueOf(row.getString("stage")),
                        closed = row.getBoolean("closed"),
                    )
                },
                competitionId.toString(),
                roundId.toString(),
            ).firstOrNull()

    private fun roundDetails(
        competitionId: UUID,
        includePanelMembers: Boolean,
        roundId: UUID? = null,
    ): List<RoundWithSiteName> {
        val roundFilter = roundId?.let { "AND r.id = ?" }.orEmpty()
        val parameters = if (roundId == null) arrayOf(competitionId.toString()) else arrayOf(competitionId.toString(), roundId.toString())
        val panelMembers =
            if (includePanelMembers) {
                jdbc
                    .query(
                        """
                        SELECT m.round_id, m.judge_id
                        FROM judging_round_panel_members m
                        JOIN judging_rounds r ON r.id = m.round_id
                        JOIN judging_sites s ON s.id = r.site_id
                        WHERE s.competition_id = ? $roundFilter
                        ORDER BY m.round_id, m.member_position
                        """.trimIndent(),
                        { row, _ -> UUID.fromString(row.getString("round_id")) to UUID.fromString(row.getString("judge_id")) },
                        *parameters,
                    ).groupBy({ it.first }, { it.second })
            } else {
                emptyMap()
            }
        val rounds =
            jdbc
                .query(
                    """
                    SELECT r.*, s.name AS round_site_name, re.entry_id AS round_entry_id FROM judging_rounds r
                    JOIN judging_sites s ON s.id = r.site_id
                    LEFT JOIN judging_round_entries re ON re.round_id = r.id
                    WHERE s.competition_id = ? $roundFilter
                    ORDER BY r.name, r.id, re.entry_id
                    """.trimIndent(),
                    { row, _ ->
                        val id = UUID.fromString(row.getString("id"))
                        val round =
                            JudgingRound(
                                id = id,
                                siteId = UUID.fromString(row.getString("site_id")),
                                stage = JudgingStage.valueOf(row.getString("stage")),
                                name = row.getString("name"),
                                closed = row.getBoolean("closed"),
                                entryIds = emptyList(),
                                panelManaged = row.getBoolean("panel_managed"),
                                panelId = row.getString("panel_id")?.let(UUID::fromString),
                            )
                        Triple(round, row.getString("round_entry_id")?.let(UUID::fromString), row.getString("round_site_name"))
                    },
                    *parameters,
                )
        return rounds
            .groupBy { it.first.id }
            .values
            .map { roundRows ->
                (val first1 = first, val third) = roundRows.first()
                RoundWithSiteName(
                    round =
                        first1.copy(
                            entryIds = roundRows.mapNotNull { it.second },
                            panelJudgeIds = panelMembers[first1.id].orEmpty(),
                        ),
                    siteName = third,
                )
            }.sortedBy { it.round.stage }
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
