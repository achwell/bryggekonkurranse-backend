package no.bryggerkonkurranse.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import no.bryggerkonkurranse.model.BeverageType
import org.hibernate.annotations.Bag
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.util.UUID

@Entity
@Table(name = "beer_entries")
class BeerEntry(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "competition_id", nullable = false) var competition: Competition,
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "brewer_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) var brewer: User,
    @field:Column(nullable = false, length = 160) var name: String,
    @field:Column(columnDefinition = "TEXT") var description: String?,
    catalogStyle: BeerStyle,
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
    @Bag
    @BatchSize(size = 32)
    var fieldValues: MutableList<RecordedEntryField> = mutableListOf()

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "style_id", nullable = false)
    var catalogStyle: BeerStyle = catalogStyle
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "style_version_id", nullable = false)
    var styleVersion: StyleGuidelineVersion = catalogStyle.category.version
        protected set

    val beverageType: BeverageType
        get() = catalogStyle.category.version.guideline.beverageType

    val style: RegisteredBeerStyle
        get() {
            val category = catalogStyle.category
            val version = category.version
            return RegisteredBeerStyle(
                styleId = checkNotNull(catalogStyle.id),
                versionId = checkNotNull(version.id),
                guidelineName = version.guideline.name,
                versionLabel = version.label,
                categoryNumber = category.number,
                categoryName = category.name,
                code = catalogStyle.code,
                name = catalogStyle.name,
            )
        }

    fun changeStyle(style: BeerStyle) {
        catalogStyle = style
        styleVersion = style.category.version
    }

    @OneToMany(mappedBy = "entry")
    var judgingAssignments: MutableSet<JudgingAssignment> = mutableSetOf()
}
