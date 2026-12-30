package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingPlanCopyRepository(
    private val jdbc: JdbcTemplate,
) {
    fun copySetup(
        sourceCompetitionId: UUID,
        targetCompetitionId: UUID,
    ) {
        val siteIds = copySites(sourceCompetitionId, targetCompetitionId)
        copySiteJudges(siteIds)
        val panelIds = copyPanels(sourceCompetitionId, targetCompetitionId, siteIds)
        copyPanelMembers(panelIds)
    }

    private fun copySites(
        sourceCompetitionId: UUID,
        targetCompetitionId: UUID,
    ): Map<UUID, UUID> {
        val sourceSites =
            jdbc
                .query(
                    "SELECT id, version_id, category_number, name FROM judging_sites WHERE competition_id = ? ORDER BY id",
                    { row, _ ->
                        SourceSite(
                            id = UUID.fromString(row.getString("id")),
                            versionId = row.getString("version_id"),
                            categoryNumber = row.getInt("category_number"),
                            name = row.getString("name"),
                        )
                    },
                    sourceCompetitionId.toString(),
                ).toList()
        return sourceSites.associate { (val id, val versionId, val categoryNumber, val name) ->
            val targetId = UUID.randomUUID()
            jdbc.update(
                "INSERT INTO judging_sites (id, competition_id, version_id, category_number, name) VALUES (?, ?, ?, ?, ?)",
                targetId.toString(),
                targetCompetitionId.toString(),
                versionId,
                categoryNumber,
                name,
            )
            id to targetId
        }
    }

    private fun copySiteJudges(siteIds: Map<UUID, UUID>) {
        siteIds.forEach { [sourceId, targetId] ->
            jdbc.update(
                "INSERT INTO judging_site_judges (site_id, judge_id) SELECT ?, judge_id FROM judging_site_judges WHERE site_id = ?",
                targetId.toString(),
                sourceId.toString(),
            )
        }
    }

    private fun copyPanels(
        sourceCompetitionId: UUID,
        targetCompetitionId: UUID,
        siteIds: Map<UUID, UUID>,
    ): Map<UUID, UUID> {
        val sourcePanels =
            jdbc
                .query(
                    "SELECT id, site_id, name FROM judging_panels WHERE competition_id = ? ORDER BY id",
                    { row, _ ->
                        SourcePanel(
                            id = UUID.fromString(row.getString("id")),
                            siteId = row.getString("site_id")?.let(UUID::fromString),
                            name = row.getString("name"),
                        )
                    },
                    sourceCompetitionId.toString(),
                ).toList()
        return sourcePanels.associate { (val id, val siteId, val name) ->
            val targetId = UUID.randomUUID()
            val targetSiteId = siteId?.let(siteIds::get)
            jdbc.update(
                "INSERT INTO judging_panels (id, competition_id, site_id, name) VALUES (?, ?, ?, ?)",
                targetId.toString(),
                targetCompetitionId.toString(),
                targetSiteId?.toString(),
                name,
            )
            id to targetId
        }
    }

    private fun copyPanelMembers(panelIds: Map<UUID, UUID>) {
        panelIds.forEach { [sourceId, targetId] ->
            jdbc.update(
                "INSERT INTO judging_panel_members (panel_id, judge_id, member_position) SELECT ?, judge_id, member_position FROM judging_panel_members WHERE panel_id = ?",
                targetId.toString(),
                sourceId.toString(),
            )
        }
    }

    private data class SourceSite(
        val id: UUID,
        val versionId: String,
        val categoryNumber: Int,
        val name: String,
    )

    private data class SourcePanel(
        val id: UUID,
        val siteId: UUID?,
        val name: String,
    )
}
