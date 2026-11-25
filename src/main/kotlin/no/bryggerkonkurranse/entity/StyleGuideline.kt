package no.bryggerkonkurranse.entity

import jakarta.persistence.CascadeType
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
import jakarta.persistence.MappedSuperclass
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.OrderColumn
import jakarta.persistence.Table
import no.bryggerkonkurranse.model.BeverageType
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@MappedSuperclass
abstract class StyleRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set
}

@Entity
@Table(name = "style_guidelines")
class StyleGuideline(
    @field:Column(nullable = false, length = 160) var name: String,

    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(nullable = false, length = 8) var beverageType: BeverageType = BeverageType.BEER,
) : StyleRecord()

@Entity
@Table(name = "style_guideline_versions")
class StyleGuidelineVersion(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "guideline_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val guideline: StyleGuideline,

    @field:Column(nullable = false, length = 80) var label: String,
) : StyleRecord() {
    @OneToMany(mappedBy = "version", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("number")
    val categories: MutableList<StyleCategory> = mutableListOf()
}

@Entity
@Table(name = "style_categories")
class StyleCategory(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "version_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val version: StyleGuidelineVersion,

    @field:Column(name = "category_number", nullable = false) val number: Int,

    @field:Column(nullable = false, length = 160) val name: String,
) : StyleRecord() {
    @OneToMany(mappedBy = "category", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("code")
    @BatchSize(size = 32)
    val styles: MutableList<BeerStyle> = mutableListOf()
}

@Entity
@Table(name = "beer_styles")
class BeerStyle(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "category_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val category: StyleCategory,

    @field:Column(name = "style_code", nullable = false, length = 16) val code: String,

    @field:Column(nullable = false, length = 160) val name: String,

    val updated: LocalDate?,

    @field:Column(columnDefinition = "TEXT") val updatedNotes: String?,

    @field:Column(columnDefinition = "TEXT") val notes: String?,

    @field:Embedded val vitals: StyleVitals?,

    @field:Embedded val profile: StyleProfile?,
) : StyleRecord() {
    @ElementCollection
    @CollectionTable(name = "style_entry_fields", joinColumns = [JoinColumn(name = "style_id")])
    @OrderColumn(name = "field_order")
    @BatchSize(size = 32)
    val entryFields: MutableList<StyleFieldDefinition> = mutableListOf()
}

@Embeddable
data class StyleVitals(
    @field:Column(name = "og_min", precision = 8, scale = 3) val ogMin: BigDecimal? = null,
    @field:Column(name = "og_max", precision = 8, scale = 3) val ogMax: BigDecimal? = null,
    @field:Column(name = "fg_min", precision = 8, scale = 3) val fgMin: BigDecimal? = null,
    @field:Column(name = "fg_max", precision = 8, scale = 3) val fgMax: BigDecimal? = null,
    @field:Column(name = "abv_min", precision = 8, scale = 3) val abvMin: BigDecimal? = null,
    @field:Column(name = "abv_max", precision = 8, scale = 3) val abvMax: BigDecimal? = null,
    @field:Column(name = "ibu_min", precision = 8, scale = 3) val ibuMin: BigDecimal? = null,
    @field:Column(name = "ibu_max", precision = 8, scale = 3) val ibuMax: BigDecimal? = null,
    @field:Column(name = "ebc_min", precision = 8, scale = 3) val ebcMin: BigDecimal? = null,
    @field:Column(name = "ebc_max", precision = 8, scale = 3) val ebcMax: BigDecimal? = null,
)

@Embeddable
data class StyleProfile(
    @field:Column(columnDefinition = "TEXT") val aroma: String? = null,
    @field:Column(columnDefinition = "TEXT") val look: String? = null,
    @field:Column(columnDefinition = "TEXT") val flavor: String? = null,
    @field:Column(columnDefinition = "TEXT") val mouthfeel: String? = null,
    @field:Column(columnDefinition = "TEXT") val examples: String? = null,
)
