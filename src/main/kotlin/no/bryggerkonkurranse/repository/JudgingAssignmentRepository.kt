package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.JudgingAssignment
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface JudgingAssignmentRepository : JpaRepository<JudgingAssignment, UUID> {
    @EntityGraph(attributePaths = ["judge"])
    fun findAllByEntryCompetitionId(competitionId: UUID): List<JudgingAssignment>

    @EntityGraph(attributePaths = ["entry"])
    fun findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(
        competitionId: UUID,
        judgeId: UUID,
    ): List<JudgingAssignment>

    fun findByIdAndEntryCompetitionId(
        id: UUID,
        competitionId: UUID,
    ): JudgingAssignment?

    fun findByIdAndEntryCompetitionIdAndJudgeId(
        id: UUID,
        competitionId: UUID,
        judgeId: UUID,
    ): JudgingAssignment?

    fun existsByRoundIdAndEntryIdAndJudgeId(
        roundId: UUID,
        entryId: UUID,
        judgeId: UUID,
    ): Boolean
}
