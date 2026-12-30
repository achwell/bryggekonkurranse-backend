package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.CompetitionStyleCategory
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface BeerEntryRepository : JpaRepository<BeerEntry, UUID> {
    @Query(value = "SELECT EXISTS(SELECT 1 FROM judging_round_entries WHERE entry_id = :entryId)", nativeQuery = true)
    fun entryIsScheduled(
        @Param("entryId") entryId: UUID,
    ): Boolean

    @Query(
        """
        select e.id from BeerEntry e
        where e.competition.id = :competitionId and e.brewer.id = :brewerId
            and (:search = '' or lower(e.name) like lower(concat('%', :search, '%')))
        """,
        countQuery = """
        select count(e) from BeerEntry e
        where e.competition.id = :competitionId and e.brewer.id = :brewerId
            and (:search = '' or lower(e.name) like lower(concat('%', :search, '%')))
        """,
    )
    fun findPageIdsByCompetitionIdAndBrewerId(
        competitionId: UUID,
        brewerId: UUID,
        search: String,
        pageable: Pageable,
    ): Page<UUID>

    @EntityGraph(attributePaths = ["catalogStyle.category.version.guideline", "fieldValues"])
    @Query("select e from BeerEntry e where e.id in (:ids)")
    fun findAllWithDetailsByIdIn(
        @Param("ids") ids: Collection<UUID>,
    ): List<BeerEntry>

    @EntityGraph(attributePaths = ["judgingAssignments.judge", "catalogStyle.category.version.guideline", "brewer"])
    fun findAllForResultsByCompetitionId(competitionId: UUID): List<BeerEntry>

    @EntityGraph(attributePaths = ["catalogStyle.category.version.guideline", "brewer"])
    fun findAllByCompetitionIdOrderByNameAscIdAsc(competitionId: UUID): List<BeerEntry>

    fun findByIdAndCompetitionId(
        id: UUID,
        competitionId: UUID,
    ): BeerEntry?

    @EntityGraph(attributePaths = ["competition", "catalogStyle.category.version.guideline"])
    fun findForJudgeSheetByIdAndCompetitionId(
        id: UUID,
        competitionId: UUID,
    ): BeerEntry?

    fun findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(
        competitionId: UUID,
        brewerId: UUID,
    ): List<BeerEntry>

    fun findByIdAndCompetitionIdAndBrewerId(
        id: UUID,
        competitionId: UUID,
        brewerId: UUID,
    ): BeerEntry?

    fun existsByCompetitionId(competitionId: UUID): Boolean

    @Query("select distinct e.competition.id from BeerEntry e where e.competition.id in :competitionIds")
    fun findCompetitionIdsWithEntries(
        @Param("competitionIds") competitionIds: Set<UUID>,
    ): Set<UUID>

    @Query("select distinct e.competition.id from BeerEntry e where e.brewer.id = :brewerId and e.competition.id in :competitionIds")
    fun findCompetitionIdsForBrewer(
        @Param("brewerId") brewerId: UUID,
        @Param("competitionIds") competitionIds: Set<UUID>,
    ): Set<UUID>

    @Query("select distinct e.styleVersion.id from BeerEntry e where e.competition.id = :competitionId")
    fun findUsedVersionIds(competitionId: UUID): Set<UUID>

    @Query(
        """
        select distinct new no.bryggerkonkurranse.entity.CompetitionStyleCategory(e.styleVersion.id, c.number)
        from BeerEntry e join e.catalogStyle s join s.category c where e.competition.id = :competitionId
    """,
    )
    fun findUsedCategories(competitionId: UUID): List<CompetitionStyleCategory>

    @Query(
        """
        select distinct new no.bryggerkonkurranse.entity.CompetitionStyleCategory(e.styleVersion.id, c.number)
        from BeerEntry e join e.catalogStyle s join s.category c
        where e.competition.id = :competitionId and e.brewer.id = :brewerId
        """,
    )
    fun findUsedCategoriesByCompetitionAndBrewer(
        competitionId: UUID,
        brewerId: UUID,
    ): List<CompetitionStyleCategory>

    fun existsByStyleVersionGuidelineId(guidelineId: UUID): Boolean
}
