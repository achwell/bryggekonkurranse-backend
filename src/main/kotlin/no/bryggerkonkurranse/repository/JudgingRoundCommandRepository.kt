package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingRoundCommandRepository(
    private val jdbc: JdbcTemplate,
) {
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
}
