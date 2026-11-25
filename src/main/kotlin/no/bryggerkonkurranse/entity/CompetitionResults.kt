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
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.OrderColumn
import jakarta.persistence.Table
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.JudgingStage
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "competition_result_publications")
class CompetitionResultPublication(
    @field:OneToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "competition_id", nullable = false, unique = true)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val competition: Competition,

    @field:Column(nullable = false) var publishedAt: Instant,

    @field:Column(nullable = false) var unscoredEntries: Int,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set

    @OneToMany(mappedBy = "publication", cascade = [CascadeType.ALL], orphanRemoval = true)
    val rows: MutableList<CompetitionResultRow> = mutableListOf()
}

@Entity
@Table(name = "competition_result_rows")
class CompetitionResultRow(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "publication_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val publication: CompetitionResultPublication,

    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(nullable = false, length = 36) val entryId: UUID,

    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(nullable = false, length = 36) val brewerId: UUID,

    @field:Column(nullable = false) val placing: Int,

    @field:Column(nullable = false, length = 160) val entryName: String,

    @field:Column(nullable = false, precision = 4, scale = 2) val averageScore: BigDecimal,

    @field:Column(nullable = false) val reviewCount: Int,

    @field:Embedded val style: RegisteredBeerStyle,

    @field:Enumerated(EnumType.STRING)
    @field:Column(length = 16) val judgingStage: JudgingStage?,

    @field:Column(length = 255) val breweryName: String? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set

    @Column(nullable = false)
    var disqualified: Boolean = false

    @ElementCollection
    @CollectionTable(name = "competition_result_reviews", joinColumns = [JoinColumn(name = "result_id")])
    @OrderColumn(name = "review_order")
    val reviews: MutableList<PublishedReview> = mutableListOf()
}

@Embeddable
data class PublishedReview(
    @field:Column(nullable = false)
    val score: Int,

    @field:Column(columnDefinition = "TEXT")
    val feedback: String?,

    @field:Column(length = 160)
    val roundName: String? = null,

    @field:JdbcTypeCode(SqlTypes.JSON)
    @field:Column(columnDefinition = "json")
    val sheet: CompletedJudgeSheet? = null,

    val reviewDate: LocalDate? = null,
)
