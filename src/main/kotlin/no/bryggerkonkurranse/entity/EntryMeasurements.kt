package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import no.bryggerkonkurranse.model.Carbonation
import no.bryggerkonkurranse.model.Sweetness
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDate

@Embeddable
data class EntryMeasurements(
    val abv: Double,
    val ibu: Double? = null,
    val ebc: Double? = null,
    val brewDate: LocalDate? = null,
    val productionDate: LocalDate? = null,

    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(length = 12)
    val sweetness: Sweetness? = null,

    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(length = 12)
    val carbonation: Carbonation? = null,
)