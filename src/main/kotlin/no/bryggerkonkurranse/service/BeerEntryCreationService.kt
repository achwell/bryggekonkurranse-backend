package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class BeerEntryCreationService(
    private val entries: BeerEntryRepository,
    private val commandAccess: BeerEntryCommandAccessService,
    private val entryStyles: BeerEntryStyleService,
    private val submissions: BeerEntrySubmissionService,
    private val measurements: BeerEntryMeasurementService,
    private val judgeEligibility: BeerEntryJudgeEligibilityService,
    private val registrationPolicy: BeerEntryRegistrationPolicy,
    private val rounds: JudgingRoundDetailsRepository,
    private val judgingSites: JudgingSiteCommandRepository,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun create(
        competitionId: UUID,
        brewerId: UUID,
        body: BeerEntryWrite,
    ): BeerEntryDetails {
        (val brewer, val competition) = commandAccess.requireWritableContext(competitionId, brewerId)
        val judgingRounds = rounds.rounds(competitionId, includePanelMembers = false)
        registrationPolicy.requireEntriesCanBeCreated(competition, judgingRounds)
        val style = entryStyles.resolveStyle(competition = competition, styleId = body.styleId, lock = true)
        judgeEligibility.requireNoConflict(
            competitionId = competitionId,
            brewerId = brewerId,
            category = style.category(),
            rounds = judgingRounds,
        )
        val entry =
            BeerEntry(
                competition = competition,
                brewer = brewer,
                name = body.name.trim(),
                description = body.description?.trim(),
                catalogStyle = style,
            )
        entry.measurements = measurements.measurements(body = body, type = entry.beverageType, required = true)
        entry.fieldValues.addAll(submissions.recordFields(style = style, submitted = body.fieldValues))
        return entries.saveAndFlush(entry).toDetails().also { judgingSites.syncSites(competitionId) }
    }
}
