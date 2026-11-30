package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Embeddable
data class RegisteredBeerStyle(
    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(nullable = false, length = 36)
    val styleId: UUID,

    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(name = "style_version_id", nullable = false, length = 36)
    val versionId: UUID,

    @field:Column(nullable = false, length = 160)
    val guidelineName: String,

    @field:Column(nullable = false, length = 80)
    val versionLabel: String,

    @field:Column(nullable = false)
    val categoryNumber: Int,

    @field:Column(nullable = false, length = 160)
    val categoryName: String,

    @field:Column(name = "style_code", nullable = false, length = 16)
    val code: String,

    @field:Column(name = "style_name", nullable = false, length = 160)
    val name: String,
)
