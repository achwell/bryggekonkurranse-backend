package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class BeerEntryStyleChangeService(
    private val entries: BeerEntryRepository,
    private val entryStyles: BeerEntryStyleService,
    private val submissions: BeerEntrySubmissionService,
    private val measurements: BeerEntryMeasurementService,
    private val judgeEligibility: BeerEntryJudgeEligibilityService,
    private val rounds: JudgingRoundDetailsRepository,
    private val judgingSites: JudgingSiteCommandRepository,
) {
    fun changeStyle(
        entry: BeerEntry,
        competition: Competition,
        competitionId: UUID,
        brewerId: UUID,
        entryId: UUID,
        body: BeerEntryWrite,
    ) {
        if (entries.entryIsScheduled(entryId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleLockedAfterScheduled"))
        }
        val judgingRounds =
            if (competition.stages().first() != JudgingStage.PRELIMINARY) {
                rounds.rounds(competitionId, includePanelMembers = false)
            } else {
                null
            }
        if (!judgingRounds.isNullOrEmpty()) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleLockedAfterFinal"))
        }
        val style = entryStyles.resolveStyle(competition = competition, styleId = body.styleId, lock = true)
        if (style.category() != entry.catalogStyle.category()) {
            judgeEligibility.requireNoConflict(
                competitionId = competitionId,
                brewerId = brewerId,
                category = style.category(),
                rounds = judgingRounds ?: rounds.rounds(competitionId, includePanelMembers = false),
            )
        }
        val recorded = submissions.recordFields(style = style, submitted = body.fieldValues)
        if (entry.fieldValues.isNotEmpty()) {
            entry.fieldValues.clear()
            entries.flush()
        }
        entry.fieldValues.addAll(recorded)
        entry.changeStyle(style)
        entry.measurements = measurements.measurements(body = body, type = entry.beverageType, required = true)
        entries.flush()
        judgingSites.syncSites(competitionId)
    }
}
