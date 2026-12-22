package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgingSiteUsageRepository(
    private val jdbc: JdbcTemplate,
) {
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
}
