package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.ZoneId

@Component
class CompetitionStatusPolicy(
    private val entries: BeerEntryRepository,
    private val judgingProgress: JudgingProgressRepository,
) {
    fun requireCompetitionStatus(
        competition: Competition,
        vararg allowed: CompetitionStatus,
    ): Competition = requireAllowed(competition, allowed.toSet())

    fun requireAllowed(
        competition: Competition,
        allowed: Set<CompetitionStatus>,
    ): Competition {
        if (competition.status !in allowed) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionReadOnly"))
        }
        return competition
    }

    fun canTransition(
        competition: Competition,
        requested: CompetitionStatus,
    ): Boolean {
        val current = competition.status
        val registrationDeadline = competition.registrationDeadline
        return current == requested ||
            when (current) {
                CompetitionStatus.PLANNING -> {
                    requested == CompetitionStatus.REGISTRATION
                }

                CompetitionStatus.REGISTRATION -> {
                    (requested == CompetitionStatus.JUDGING && judgingProgress.readyForJudging(checkNotNull(competition.id))) ||
                        (requested == CompetitionStatus.PLANNING && !entries.existsByCompetitionId(checkNotNull(competition.id)))
                }

                CompetitionStatus.JUDGING -> {
                    requested == CompetitionStatus.COMPLETED ||
                        (
                            requested == CompetitionStatus.REGISTRATION &&
                                !judgingProgress
                                    .hasJudgingBeenDone(checkNotNull(competition.id)) &&
                                (registrationDeadline == null || !registrationDeadline.isBefore(LocalDate.now(ZoneId.of("Europe/Oslo"))))
                        )
                }

                CompetitionStatus.COMPLETED -> {
                    requested == CompetitionStatus.JUDGING || requested == CompetitionStatus.ARCHIVED
                }

                CompetitionStatus.ARCHIVED -> {
                    requested == CompetitionStatus.COMPLETED
                }
            }
    }
}
