package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.JudgingPanel
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingPanelCommandRepository(
    private val jdbc: JdbcTemplate,
) {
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
        jdbc
            .update(
                "UPDATE judging_panels SET site_id = ?, name = ? WHERE id = ?",
                panel.siteId?.toString(),
                panel.name,
                panel.id.toString(),
            )
        jdbc.update("DELETE FROM judging_panel_members WHERE panel_id = ?", panel.id.toString())
        jdbc.batchUpdate(
            "INSERT INTO judging_panel_members (panel_id, judge_id, member_position) VALUES (?, ?, ?)",
            panel.judgeIds.mapIndexed { index, id -> arrayOf<Any>(panel.id.toString(), id.toString(), index + 1) },
        )
    }

    fun deletePanel(
        competitionId: UUID,
        panelId: UUID,
    ): Int {
        jdbc.update("DELETE FROM judging_panel_members WHERE panel_id = ?", panelId.toString())
        return jdbc.update("DELETE FROM judging_panels WHERE competition_id = ? AND id = ?", competitionId.toString(), panelId.toString())
    }
}
