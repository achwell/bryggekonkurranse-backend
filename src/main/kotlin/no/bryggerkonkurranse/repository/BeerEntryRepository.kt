package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.BeerEntry
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface BeerEntryRepository : JpaRepository<BeerEntry, UUID> {
    @EntityGraph(attributePaths = ["judgingAssignments"])
    fun findAllForResultsByCompetitionId(competitionId: UUID): List<BeerEntry>

    fun findAllByCompetitionIdOrderByNameAscIdAsc(competitionId: UUID): List<BeerEntry>

    fun findByIdAndCompetitionId(id: UUID, competitionId: UUID): BeerEntry?

    fun findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(competitionId: UUID, brewerId: UUID): List<BeerEntry>

    fun findByIdAndCompetitionIdAndBrewerId(id: UUID, competitionId: UUID, brewerId: UUID): BeerEntry?

    fun existsByCompetitionId(competitionId: UUID): Boolean

    @Query("select distinct e.style.versionId from BeerEntry e where e.competition.id = :competitionId")
    fun findUsedVersionIds(competitionId: UUID): Set<UUID>
}

