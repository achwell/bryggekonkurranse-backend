package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class StyleGuidelineSettingsRepository(
    private val jdbc: JdbcTemplate,
) {
    fun defaultGuidelineId(): UUID? =
        jdbc
            .query(
                "SELECT default_guideline_id FROM style_guideline_settings WHERE id = ?",
                { row, _ -> row.getString("default_guideline_id")?.let(UUID::fromString) },
                SETTINGS_ID,
            ).singleOrNull()

    fun setDefaultGuideline(id: UUID) {
        jdbc.update("UPDATE style_guideline_settings SET default_guideline_id = ? WHERE id = ?", id.toString(), SETTINGS_ID)
    }

    fun defaultVersionId(guidelineId: UUID): UUID? =
        jdbc
            .query(
                "SELECT version_id FROM style_guideline_default_versions WHERE guideline_id = ?",
                { row, _ -> UUID.fromString(row.getString("version_id")) },
                guidelineId.toString(),
            ).singleOrNull()

    fun setDefaultVersion(
        guidelineId: UUID,
        versionId: UUID,
    ) {
        jdbc.update(
            """
            INSERT INTO style_guideline_default_versions (guideline_id, version_id) VALUES (?, ?)
            ON DUPLICATE KEY UPDATE version_id = VALUES(version_id)
            """.trimIndent(),
            guidelineId.toString(),
            versionId.toString(),
        )
    }

    companion object {
        private const val SETTINGS_ID = "00000000-0000-0000-0000-000000000001"
    }
}
