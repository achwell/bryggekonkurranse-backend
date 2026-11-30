package no.bryggerkonkurranse.entity

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.time.Instant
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

