package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.JudgingAssignment
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface JudgingAssignmentRepository : JpaRepository<JudgingAssignment, UUID> {
    @Query("select distinct a.entry.competition.id from JudgingAssignment a where a.judge.id = :judgeId")
    fun findAssignedCompetitionIds(
        @Param("judgeId") judgeId: UUID,
    ): Set<UUID>

    @Query("select distinct a.entry.competition.id from JudgingAssignment a where a.judge.id = :judgeId and a.reviewDate is not null")
    fun findJudgedCompetitionIds(
        @Param("judgeId") judgeId: UUID,
    ): Set<UUID>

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
