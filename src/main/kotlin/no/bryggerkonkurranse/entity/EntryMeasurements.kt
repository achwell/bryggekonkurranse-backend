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
    var abv: Double,
    var ibu: Double? = null,
    var ebc: Double? = null,
    var brewDate: LocalDate? = null,
    var productionDate: LocalDate? = null,
    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(length = 12)
    var sweetness: Sweetness? = null,
    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(length = 12)
    var carbonation: Carbonation? = null,
)
