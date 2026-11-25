package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.CompetitionResultPublication
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CompetitionResultRepository : JpaRepository<CompetitionResultPublication, UUID> {
    fun findByCompetitionId(competitionId: UUID): CompetitionResultPublication?
}
