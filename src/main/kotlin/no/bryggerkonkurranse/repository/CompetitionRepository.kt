package no.bryggerkonkurranse.repository

import jakarta.persistence.LockModeType
import no.bryggerkonkurranse.entity.Competition
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface CompetitionRepository : JpaRepository<Competition, UUID> {
    @EntityGraph(attributePaths = ["styleVersions", "styleVersions.guideline"])
    fun findAllByOrderByNameAsc(): List<Competition>

    @EntityGraph(attributePaths = ["styleVersions", "styleVersions.guideline", "organization"])
    fun findDetailsById(id: UUID): Competition?

    @Query("select distinct c from Competition c left join fetch c.organization left join fetch c.coOrganizers where c.id = :id")
    fun findWithOrganization(id: UUID): Competition?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Competition c where c.id = :id")
    fun lockById(id: UUID): Competition?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select distinct c from Competition c left join fetch c.organization left join fetch c.coOrganizers where c.id = :id")
    fun lockByIdWithOrganization(id: UUID): Competition?
}
