package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Embeddable
data class CompetitionStyleCategory(
    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(nullable = false, length = 36) var versionId: UUID,
    @field:Column(nullable = false) var categoryNumber: Int,
)
