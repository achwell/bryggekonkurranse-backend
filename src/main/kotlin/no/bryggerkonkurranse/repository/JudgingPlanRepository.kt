package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingStage
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingPlanRepository(private val jdbc: JdbcTemplate) {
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
                    SELECT 1 FROM beer_entries e WHERE e.competition_id = s.competition_id
                        AND e.style_version_id = s.version_id AND e.category_number = s.category_number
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
                )
            },
            competitionId.toString(),
        ).sortedBy { it.stage }
    }

    fun syncSites(competitionId: UUID) {
        jdbc.update(
            """
            DELETE s FROM judging_sites s
            LEFT JOIN judging_rounds r ON r.site_id = s.id
            LEFT JOIN beer_entries e ON e.competition_id = s.competition_id AND e.style_version_id = s.version_id
                AND e.category_number = s.category_number
            WHERE s.competition_id = ? AND r.id IS NULL AND e.id IS NULL
            """.trimIndent(),
            competitionId.toString(),
        )
        jdbc.update(
            """
            INSERT INTO judging_sites (id, competition_id, version_id, category_number, name)
            SELECT UUID(), e.competition_id, e.style_version_id, e.category_number, MAX(e.category_name)
            FROM beer_entries e
            LEFT JOIN judging_sites s ON s.competition_id = e.competition_id AND s.version_id = e.style_version_id
                AND s.category_number = e.category_number
            WHERE e.competition_id = ? AND s.id IS NULL
            GROUP BY e.competition_id, e.style_version_id, e.category_number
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
            "INSERT INTO judging_rounds (id, site_id, stage, name) VALUES (?, ?, ?, ?)",
            round.id.toString(), round.siteId.toString(), round.stage.name, round.name,
        )
        jdbc.batchUpdate(
            "INSERT INTO judging_round_entries (round_id, entry_id) VALUES (?, ?)",
            round.entryIds.map { arrayOf<Any>(round.id.toString(), it.toString()) },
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
