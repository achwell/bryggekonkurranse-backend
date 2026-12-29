package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

data class BeerEntryCommandContext(
    val brewer: User,
    val competition: Competition,
)

@Service
class BeerEntryCommandAccessService(
    private val users: UserRepository,
    private val competitions: CompetitionRepository,
    private val registrationPolicy: BeerEntryRegistrationPolicy,
) {
    fun requireWritableContext(
        competitionId: UUID,
        brewerId: UUID,
    ): BeerEntryCommandContext {
        val brewer = requireBrewer(users.lockById(brewerId))
        val competition = competitions.lockById(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (DemoTenantBoundary.isDemoFixtureUser(brewer) != DemoTenantBoundary.isDemoOrganization(competition.organization?.id)) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        registrationPolicy.requireRegistrationOpen(competition)
        return BeerEntryCommandContext(brewer = brewer, competition = competition)
    }
}
