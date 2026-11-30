package no.bryggerkonkurranse.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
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
import jakarta.persistence.OrderColumn
import jakarta.persistence.Table
import no.bryggerkonkurranse.model.JudgingStage
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.util.UUID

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

    @field:Column(nullable = false) val averageScore: Double,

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
