package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "judging_assignments", uniqueConstraints = [UniqueConstraint(columnNames = ["round_id", "entry_id", "judge_id"])])
class JudgingAssignment(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "entry_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val entry: BeerEntry,

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "judge_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val judge: User,

    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(nullable = false, length = 36) val roundId: UUID,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set

    var score: Int? = null

    @Column(columnDefinition = "TEXT")
    var feedback: String? = null

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    var sheet: CompletedJudgeSheet? = null

    var reviewDate: LocalDate? = null
}
