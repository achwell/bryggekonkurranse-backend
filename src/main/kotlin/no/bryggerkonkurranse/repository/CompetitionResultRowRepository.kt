package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.CompetitionResultRow
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface CompetitionResultRowRepository : JpaRepository<CompetitionResultRow, UUID> {
    interface RoundResultProjection {
        val rowId: String
        val ranking: Long
        val averageScore: Double
        val reviewCount: Long
    }

    @Query(
        value =
            """
            select r.id from CompetitionResultRow r
            where r.publication.competition.id = :competitionId and r.disqualified = false
              and (:search = '' or lower(r.entryName) like lower(concat('%', :search, '%'))
                or lower(r.style.name) like lower(concat('%', :search, '%'))
                or lower(coalesce(r.breweryName, '')) like lower(concat('%', :search, '%')))
            order by case when :sort = 'name' and :descending = false then r.entryName end asc,
              case when :sort = 'name' and :descending = true then r.entryName end desc,
              case when :sort = 'score' and :descending = false then r.averageScore end asc,
              case when :sort = 'score' and :descending = true then r.averageScore end desc,
              case when :sort = 'rank' and :descending = false then r.placing end asc,
              case when :sort = 'rank' and :descending = true then r.placing end desc, r.entryId
            """.trimIndent(),
        countQuery =
            """
            select count(r) from CompetitionResultRow r
            where r.publication.competition.id = :competitionId and r.disqualified = false
              and (:search = '' or lower(r.entryName) like lower(concat('%', :search, '%'))
                or lower(r.style.name) like lower(concat('%', :search, '%'))
                or lower(coalesce(r.breweryName, '')) like lower(concat('%', :search, '%')))
            """.trimIndent(),
    )
    fun findResultIdsPage(
        @Param("competitionId") competitionId: UUID,
        @Param("search") search: String,
        @Param("sort") sort: String,
        @Param("descending") descending: Boolean,
        pageable: Pageable,
    ): Page<UUID>

    @Query(
        value =
            """
            select r.id as rowId, rank() over (order by avg(rv.score) desc) as ranking,
              avg(rv.score) as averageScore, count(rv.score) as reviewCount
            from competition_result_reviews rv
              join competition_result_rows r on r.id = rv.result_id
              join competition_result_publications p on p.id = r.publication_id
            where p.competition_id = :competitionId and rv.round_id = :roundId and r.disqualified = false
              and (:search = '' or lower(r.entry_name) like lower(concat('%', :search, '%'))
                or lower(r.style_name) like lower(concat('%', :search, '%'))
                or lower(coalesce(r.brewery_name, '')) like lower(concat('%', :search, '%')))
            group by r.id, r.entry_id, r.entry_name
            order by case when :sort = 'name' and :descending = false then r.entry_name end asc,
              case when :sort = 'name' and :descending = true then r.entry_name end desc,
              case when (:sort = 'score' and :descending = false) or (:sort = 'rank' and :descending = true)
                then avg(rv.score) end asc,
              case when (:sort = 'score' and :descending = true) or (:sort = 'rank' and :descending = false)
                then avg(rv.score) end desc, r.entry_id
            """.trimIndent(),
        countQuery =
            """
            select count(distinct r.id)
            from competition_result_reviews rv
              join competition_result_rows r on r.id = rv.result_id
              join competition_result_publications p on p.id = r.publication_id
            where p.competition_id = :competitionId and rv.round_id = :roundId and r.disqualified = false
              and (:search = '' or lower(r.entry_name) like lower(concat('%', :search, '%'))
                or lower(r.style_name) like lower(concat('%', :search, '%'))
                or lower(coalesce(r.brewery_name, '')) like lower(concat('%', :search, '%')))
            """.trimIndent(),
        nativeQuery = true,
    )
    fun findRoundResultPage(
        @Param("competitionId") competitionId: UUID,
        @Param("roundId") roundId: String,
        @Param("search") search: String,
        @Param("sort") sort: String,
        @Param("descending") descending: Boolean,
        pageable: Pageable,
    ): Page<RoundResultProjection>
}
