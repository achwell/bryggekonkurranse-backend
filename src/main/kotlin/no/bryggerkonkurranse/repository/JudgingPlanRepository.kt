package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingStage
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingPlanRepository(private val jdbc: JdbcTemplate) {
    fun judgeNumbers(competitionId: UUID): Map<UUID, Int> = jdbc.query(
        "SELECT judge_id, judge_number FROM competition_judge_numbers WHERE competition_id = ?",
        { row, _ -> UUID.fromString(row.getString("judge_id")) to row.getInt("judge_number") },
        competitionId.toString(),
    ).toMap()

    // Call with the competition locked. Keep numbers reserved even if assignments are removed.
    fun registerJudgeNumbers(competitionId: UUID, judgeIds: Collection<UUID>) {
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

    fun sites(competitionId: UUID, activeOnly: Boolean = false): List<JudgingSite> {
        val judges = jdbc.query(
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
                    id, UUID.fromString(row.getString("version_id")), row.getInt("category_number"),
                    row.getString("name"), judges[id].orEmpty(),
                )
            },
            competitionId.toString(), activeOnly,
        )
    }

    fun panels(competitionId: UUID): List<JudgingPanel> = jdbc.query(
        "SELECT id, name, judge_ids FROM judging_panels WHERE competition_id = ? ORDER BY name, id",
        { row, _ ->
            JudgingPanel(
                UUID.fromString(row.getString("id")), row.getString("name"),
                row.getString("judge_ids").split(",").map(UUID::fromString),
            )
        },
        competitionId.toString(),
    )

    fun insertPanel(competitionId: UUID, panel: JudgingPanel) {
        jdbc.update(
            "INSERT INTO judging_panels (id, competition_id, name, judge_ids) VALUES (?, ?, ?, ?)",
            panel.id.toString(), competitionId.toString(), panel.name, panel.judgeIds.joinToString(","),
        )
    }

    fun rounds(competitionId: UUID): List<JudgingRound> {
        val entries = jdbc.query(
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
        return jdbc.query(
            """
            SELECT r.* FROM judging_rounds r JOIN judging_sites s ON s.id = r.site_id
            WHERE s.competition_id = ?
            ORDER BY r.name, r.id
            """.trimIndent(),
            { row, _ ->
                val id = UUID.fromString(row.getString("id"))
                JudgingRound(
                    id, UUID.fromString(row.getString("site_id")), JudgingStage.valueOf(row.getString("stage")),
                    row.getString("name"), row.getBoolean("closed"), entries[id].orEmpty(),
                    panelJudgeIds = row.getString("panel_judge_ids")?.let { ids ->
                        if (ids.isEmpty()) emptyList() else ids.split(",").map(UUID::fromString)
                    },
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

    fun updateSite(siteId: UUID, name: String, judges: Set<UUID>) {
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
        jdbc.update(
            "INSERT INTO judging_rounds (id, site_id, stage, name, panel_judge_ids) VALUES (?, ?, ?, ?, ?)",
            round.id.toString(), round.siteId.toString(), round.stage.name, round.name, round.panelJudgeIds?.joinToString(","),
        )
        jdbc.batchUpdate(
            "INSERT INTO judging_round_entries (round_id, entry_id) VALUES (?, ?)",
            round.entryIds.map { arrayOf<Any>(round.id.toString(), it.toString()) },
        )
    }

    fun assignPanel(roundId: UUID, panel: JudgingPanel) {
        jdbc.update(
            "UPDATE judging_rounds SET panel_id = ?, panel_judge_ids = ? WHERE id = ?",
            panel.id.toString(), panel.judgeIds.joinToString(","), roundId.toString(),
        )
    }

    fun deleteRound(roundId: UUID) {
        jdbc.update("DELETE FROM judging_rounds WHERE id = ?", roundId.toString())
    }

    fun closeRound(roundId: UUID) {
        jdbc.update("UPDATE judging_rounds SET closed = TRUE WHERE id = ?", roundId.toString())
    }

    fun entryIsScheduled(entryId: UUID): Boolean = jdbc.queryForObject(
        "SELECT EXISTS(SELECT 1 FROM judging_round_entries WHERE entry_id = ?)", Boolean::class.java,
        entryId.toString(),
    ) == true
}
