package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.JudgingAssignment
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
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

    @Query(
        value = """
            select a.id
            from judging_assignments a
            join beer_entries e on e.id = a.entry_id
            join judging_rounds r on r.id = a.round_id
            join beer_styles target_style on target_style.id = e.style_id
            join style_categories target_category on target_category.id = target_style.category_id
            where e.competition_id = :competitionId and a.judge_id = :judgeId
                and e.disqualification_comment is null
                and (:search = '' or lower(e.name) like lower(concat('%', :search, '%')))
                and not exists (
                    select 1
                    from beer_entries brewer_entry
                    join beer_styles brewer_style on brewer_style.id = brewer_entry.style_id
                    join style_categories brewer_category on brewer_category.id = brewer_style.category_id
                    where brewer_entry.competition_id = e.competition_id and brewer_entry.brewer_id = :judgeId
                        and (
                            (r.stage <> 'OVERALL_FINAL'
                                and target_category.version_id = brewer_category.version_id
                                and target_category.category_number = brewer_category.category_number)
                            or (r.stage = 'OVERALL_FINAL' and exists (
                                select 1
                                from judging_round_entries re
                                join beer_entries overall_entry on overall_entry.id = re.entry_id
                                join beer_styles overall_style on overall_style.id = overall_entry.style_id
                                join style_categories overall_category on overall_category.id = overall_style.category_id
                                where re.round_id = r.id
                                    and overall_category.version_id = brewer_category.version_id
                                    and overall_category.category_number = brewer_category.category_number
                            ))
                        )
                )
            order by case when :descending = true then e.name end desc,
                case when :descending = false then e.name end asc, a.id asc
        """,
        countQuery = """
            select count(a.id)
            from judging_assignments a
            join beer_entries e on e.id = a.entry_id
            join judging_rounds r on r.id = a.round_id
            join beer_styles target_style on target_style.id = e.style_id
            join style_categories target_category on target_category.id = target_style.category_id
            where e.competition_id = :competitionId and a.judge_id = :judgeId
                and e.disqualification_comment is null
                and (:search = '' or lower(e.name) like lower(concat('%', :search, '%')))
                and not exists (
                    select 1
                    from beer_entries brewer_entry
                    join beer_styles brewer_style on brewer_style.id = brewer_entry.style_id
                    join style_categories brewer_category on brewer_category.id = brewer_style.category_id
                    where brewer_entry.competition_id = e.competition_id and brewer_entry.brewer_id = :judgeId
                        and (
                            (r.stage <> 'OVERALL_FINAL'
                                and target_category.version_id = brewer_category.version_id
                                and target_category.category_number = brewer_category.category_number)
                            or (r.stage = 'OVERALL_FINAL' and exists (
                                select 1
                                from judging_round_entries re
                                join beer_entries overall_entry on overall_entry.id = re.entry_id
                                join beer_styles overall_style on overall_style.id = overall_entry.style_id
                                join style_categories overall_category on overall_category.id = overall_style.category_id
                                where re.round_id = r.id
                                    and overall_category.version_id = brewer_category.version_id
                                    and overall_category.category_number = brewer_category.category_number
                            ))
                        )
                )
        """,
        nativeQuery = true,
    )
    fun findEligibleAssignmentIds(
        @Param("competitionId") competitionId: UUID,
        @Param("judgeId") judgeId: UUID,
        @Param("search") search: String,
        @Param("descending") descending: Boolean,
        pageable: Pageable,
    ): Page<String>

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
    fun findAllWithDetailsByIdIn(@Param("ids") ids: Collection<UUID>): List<JudgingAssignment>

    @EntityGraph(attributePaths = ["judge"])
    fun findAllByEntryIdAndRoundIdOrderByIdAsc(entryId: UUID, roundId: UUID): List<JudgingAssignment>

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
