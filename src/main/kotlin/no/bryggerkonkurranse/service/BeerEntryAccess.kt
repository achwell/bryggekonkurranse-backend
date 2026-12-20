package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

internal fun requireBrewer(user: User?): User {
    if (user == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
    if (!user.isMaster() && Role.BREWER !in user.roles) throw ResponseStatusException(HttpStatus.FORBIDDEN)
    return user
}

internal fun BeerEntryRepository.findOwnEntry(
    competitionId: UUID,
    brewerId: UUID,
    entryId: UUID,
): BeerEntry = findByIdAndCompetitionIdAndBrewerId(entryId, competitionId, brewerId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
