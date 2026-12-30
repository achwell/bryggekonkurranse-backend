package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.JudgingAssignment
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface JudgingAssignmentRepository : JpaRepository<JudgingAssignment, UUID> {
    @Query(
        value = """
            SELECT DISTINCT a.judge_id
            FROM judging_rounds r
            JOIN judging_assignments a ON a.round_id = r.id
            WHERE r.competition_id = :competitionId AND r.site_id = :siteId AND r.closed = FALSE
        """,
        nativeQuery = true,
    )
    fun findJudgeIdsAssignedToOpenRounds(
        @Param("competitionId") competitionId: UUID,
        @Param("siteId") siteId: UUID,
    ): Set<String>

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

    @EntityGraph(attributePaths = ["entry", "judge"])
    fun findAllByRoundId(roundId: UUID): List<JudgingAssignment>

    @EntityGraph(attributePaths = ["entry", "judge"])
    fun findAllByRoundIdIn(roundIds: Set<UUID>): List<JudgingAssignment>

    @EntityGraph(
        attributePaths = [
            "entry.catalogStyle.category.version.guideline",
            "entry.catalogStyle.entryFields",
            "entry.competition",
            "entry.fieldValues",
            "entry.fieldValues.baseStyle.category",
            "judge",
        ],
    )
    @Query("select distinct a from JudgingAssignment a where a.id in :ids")
    fun findAllWithDetailsByIdIn(
        @Param("ids") ids: Collection<UUID>,
    ): List<JudgingAssignment>

    @EntityGraph(attributePaths = ["judge"])
    fun findAllByEntryIdAndRoundIdOrderByIdAsc(
        entryId: UUID,
        roundId: UUID,
    ): List<JudgingAssignment>

    @EntityGraph(attributePaths = ["entry.catalogStyle.category.version.guideline", "entry.competition", "judge"])
    fun findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(
        competitionId: UUID,
        judgeId: UUID,
    ): List<JudgingAssignment>

    fun findByIdAndEntryCompetitionId(
        id: UUID,
        competitionId: UUID,
    ): JudgingAssignment?

    @EntityGraph(attributePaths = ["entry.catalogStyle.category.version.guideline", "entry.competition", "judge"])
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
