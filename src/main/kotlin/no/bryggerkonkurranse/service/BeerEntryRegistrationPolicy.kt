package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.util.requireOpenRegistration
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ResponseStatusException
import java.time.Clock

@Component
class BeerEntryRegistrationPolicy(
    private val clock: Clock,
) {
    fun requireRegistrationOpen(competition: Competition) {
        if (competition.status != CompetitionStatus.REGISTRATION) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntriesUnavailableForStatus"))
        }
        requireOpenRegistration(competition.registrationDeadline, clock)
    }

    fun requireEntriesCanBeCreated(
        competition: Competition,
        rounds: List<JudgingRound>,
    ) {
        if (rounds.any { it.stage != competition.stages().first() } ||
            (rounds.isNotEmpty() && competition.stages().first() != JudgingStage.PRELIMINARY)
        ) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntriesClosed"))
        }
    }
}
