package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Embeddable
data class RecordedEntryField(
    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(name = "style_id", nullable = false, length = 36)
    val styleId: UUID,

    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(name = "field_id", nullable = false, length = 36)
    val fieldId: UUID,

    @field:Column(name = "field_value", columnDefinition = "TEXT")
    val value: String?,

    @field:ManyToOne(fetch = FetchType.LAZY)
    @field:JoinColumn(name = "base_style_id")
    val baseStyle: BeerStyle? = null,
)
