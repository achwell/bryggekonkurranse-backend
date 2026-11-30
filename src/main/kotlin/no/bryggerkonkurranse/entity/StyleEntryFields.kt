package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import no.bryggerkonkurranse.model.StyleEntryFieldType
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Embeddable
data class StyleFieldDefinition(
    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(name = "field_id", nullable = false, length = 36)
    val id: UUID,

    @field:Column(nullable = false, length = 120)
    val label: String,

    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(name = "field_type", nullable = false, length = 16)
    val type: StyleEntryFieldType,

    @field:Column(name = "is_required", nullable = false)
    val required: Boolean,
)

