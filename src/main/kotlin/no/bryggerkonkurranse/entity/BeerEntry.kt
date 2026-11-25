package no.bryggerkonkurranse.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Embeddable
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderColumn
import jakarta.persistence.Table
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.Carbonation
import no.bryggerkonkurranse.model.Sweetness
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "beer_entries")
class BeerEntry(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "competition_id", nullable = false) val competition: Competition,

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "brewer_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val brewer: User,

    @field:Column(nullable = false, length = 160) var name: String,

    @field:Column(columnDefinition = "TEXT") var description: String?,

    @field:Embedded var style: RegisteredBeerStyle,

    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(nullable = false, length = 8) var beverageType: BeverageType,

    @field:Embedded var measurements: EntryMeasurements? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set

    @Column(name = "disqualification_comment", columnDefinition = "TEXT")
    var disqualificationComment: String? = null

    @ElementCollection
    @CollectionTable(name = "beer_entry_field_values", joinColumns = [JoinColumn(name = "entry_id")])
    @OrderColumn(name = "field_order")
    @BatchSize(size = 32)
    val fieldValues: MutableList<RecordedEntryField> = mutableListOf()

    @OneToMany(mappedBy = "entry")
    val judgingAssignments: Set<JudgingAssignment> = emptySet()
}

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

@Embeddable
data class EntryMeasurements(
    @field:Column(precision = 6, scale = 3)
    val abv: BigDecimal,

    @field:Column(precision = 8, scale = 3)
    val ibu: BigDecimal? = null,

    @field:Column(precision = 8, scale = 3)
    val ebc: BigDecimal? = null,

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
