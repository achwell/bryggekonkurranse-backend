package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import no.bryggerkonkurranse.model.BeverageType
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "style_guidelines")
class StyleGuideline(
    @field:Column(nullable = false, length = 160) var name: String,

    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(nullable = false, length = 8) var beverageType: BeverageType = BeverageType.BEER,
) : StyleRecord()


