package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import no.bryggerkonkurranse.model.JudgingStage
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

@Embeddable
data class CompetitionJudgingStage(
    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(nullable = false, length = 16)
    val stage: JudgingStage,

    @field:Column(name = "stage_position")
    val position: Int?,

    @field:Column(name = "advance_count")
    val advanceCount: Int?,
)
