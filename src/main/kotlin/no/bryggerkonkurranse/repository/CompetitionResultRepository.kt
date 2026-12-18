package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.CompetitionResultPublication
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface CompetitionResultRepository : JpaRepository<CompetitionResultPublication, UUID> {
    fun findByCompetitionId(competitionId: UUID): CompetitionResultPublication?

    @EntityGraph(attributePaths = ["rows"])
    fun findWithRowsByCompetitionId(competitionId: UUID): CompetitionResultPublication?

    @EntityGraph(attributePaths = ["rows", "competition"])
    fun findWithRowsAndCompetitionByCompetitionId(competitionId: UUID): CompetitionResultPublication?

    @Modifying
    @Query(
        """
        update CompetitionResultRow row
        set row.disqualified = :disqualified
        where row.entryId = :entryId and row.publication.competition.id = :competitionId
        """,
    )
    fun setEntryDisqualified(
        @Param("competitionId") competitionId: UUID,
        @Param("entryId") entryId: UUID,
        @Param("disqualified") disqualified: Boolean,
    ): Int
}
