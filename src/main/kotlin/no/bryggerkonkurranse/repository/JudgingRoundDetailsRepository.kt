package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingRoundDetailsRepository(
    private val jdbc: JdbcTemplate,
) {
    data class RoundWithSiteName(
        val round: JudgingRound,
        val siteName: String,
    )

    fun rounds(
        competitionId: UUID,
        includePanelMembers: Boolean = true,
    ): List<JudgingRound> = roundDetails(competitionId, includePanelMembers).map { it.round }

    fun roundsWithSiteNames(competitionId: UUID): List<RoundWithSiteName> = roundDetails(competitionId, includePanelMembers = false)

    fun round(
        competitionId: UUID,
        roundId: UUID,
        includePanelMembers: Boolean = false,
    ): JudgingRound? = roundDetails(competitionId, includePanelMembers, roundId).firstOrNull()?.round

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
                ).toList()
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

}
