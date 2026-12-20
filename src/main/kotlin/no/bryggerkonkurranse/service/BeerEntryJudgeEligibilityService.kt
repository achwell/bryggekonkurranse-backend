package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class BeerEntryJudgeEligibilityService(
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
) {
    fun requireNoConflict(
        competitionId: UUID,
        brewerId: UUID,
        category: JudgingCategory,
        rounds: List<JudgingRound>,
    ) {
        val judgeAssignments = assignments.findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, brewerId)
        if (judgeAssignments.isEmpty()) return

        val eligibility = JudgingEligibility(entries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds = rounds)
        if (judgeAssignments.any { category in eligibility.categoriesFor(entryId = checkNotNull(it.entry.id), roundId = it.roundId) }) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeAlreadyInCategory"))
        }
    }
}
