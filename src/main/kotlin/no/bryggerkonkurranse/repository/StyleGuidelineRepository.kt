package no.bryggerkonkurranse.repository

import jakarta.persistence.LockModeType
import no.bryggerkonkurranse.entity.StyleGuideline
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface StyleGuidelineRepository : JpaRepository<StyleGuideline, UUID> {
    fun findAllByOrderByNameAsc(): List<StyleGuideline>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from StyleGuideline g where g.id = :id")
    fun lockById(id: UUID): StyleGuideline?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from StyleGuideline g where g.id = (select s.version.guideline.id from BeerStyle s where s.id = :styleId)")
    fun lockByStyleId(styleId: UUID): StyleGuideline?
}
