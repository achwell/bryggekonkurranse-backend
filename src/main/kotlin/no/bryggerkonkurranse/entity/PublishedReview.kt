package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.JudgingStage
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDate
import java.util.UUID

@Embeddable
data class PublishedReview(
    @field:Column(nullable = false)
    var score: Int,
    @field:Column(columnDefinition = "TEXT")
    var feedback: String?,
    @field:Column(length = 160)
    var roundName: String? = null,
    @field:JdbcTypeCode(SqlTypes.JSON)
    @field:Column(columnDefinition = "json")
    var sheet: CompletedJudgeSheet? = null,
    var reviewDate: LocalDate? = null,
    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(length = 36)
    var roundId: UUID? = null,
    @field:Enumerated(EnumType.STRING)
    @field:Column(length = 16)
    var roundStage: JudgingStage? = null,
    @field:Column(length = 255) var judgeName: String? = null,
    var judgeNumber: Int? = null,
)
