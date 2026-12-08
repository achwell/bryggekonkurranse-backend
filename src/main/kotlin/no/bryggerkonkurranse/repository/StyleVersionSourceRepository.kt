package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.model.StyleVersionWrite
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import java.util.UUID

@Repository
class StyleVersionSourceRepository(
    private val jdbc: JdbcTemplate,
    private val json: ObjectMapper,
) {
    data class Source(
        val stored: StyleVersionWrite,
        val imported: StyleVersionWrite?,
    )

    fun find(versionId: UUID): Source? =
        jdbc
            .query(
                "SELECT source_json, import_source_json FROM style_version_sources WHERE version_id = ?",
                { row, _ ->
                    Source(
                        json.readValue(row.getString("source_json"), StyleVersionWrite::class.java),
                        row.getString("import_source_json")?.let { json.readValue(it, StyleVersionWrite::class.java) },
                    )
                },
                versionId.toString(),
            ).singleOrNull()

    fun originalVersionIds(guidelineId: UUID): Set<UUID> =
        jdbc
            .query(
                """
                SELECT s.version_id FROM style_version_sources s
                JOIN style_guideline_versions v ON v.id = s.version_id
                WHERE v.guideline_id = ? AND s.original_file
                """.trimIndent(),
                { row, _ -> UUID.fromString(row.getString("version_id")) },
                guidelineId.toString(),
            ).toSet()

    fun hasOriginal(versionId: UUID): Boolean =
        jdbc
            .query(
                "SELECT original_file FROM style_version_sources WHERE version_id = ?",
                { row, _ -> row.getBoolean("original_file") },
                versionId.toString(),
            ).singleOrNull() == true

    fun save(
        versionId: UUID,
        source: StyleVersionWrite,
        originalFile: Boolean,
    ) {
        jdbc.update(
            """
            INSERT INTO style_version_sources (version_id, source_json, original_file) VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE source_json = VALUES(source_json), original_file = VALUES(original_file),
                import_source_json = NULL
            """.trimIndent(),
            versionId.toString(),
            json.writeValueAsString(source),
            originalFile,
        )
    }
}
