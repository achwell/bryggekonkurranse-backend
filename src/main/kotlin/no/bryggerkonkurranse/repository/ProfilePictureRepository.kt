package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForList
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class ProfilePictureRepository(
    private val jdbc: JdbcTemplate,
) {
    fun revision(userId: UUID): String? =
        jdbc
            .queryForList<String>("SELECT revision FROM profile_pictures WHERE user_id = ?", userId.toString())
            .singleOrNull()

    fun content(userId: UUID): ByteArray? =
        jdbc
            .query("SELECT content FROM profile_pictures WHERE user_id = ?", { row, _ -> row.getBytes(1) }, userId.toString())
            .singleOrNull()

    fun save(
        userId: UUID,
        content: ByteArray,
    ) {
        jdbc.update(
            """
            INSERT INTO profile_pictures (user_id, revision, content) VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE revision = VALUES(revision), content = VALUES(content)
            """.trimIndent(),
            userId.toString(),
            UUID.randomUUID().toString(),
            content,
        )
    }
}
