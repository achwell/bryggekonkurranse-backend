package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Component
class JudgingRoundValidator(
    private val assignments: JudgingAssignmentRepository,
) {
    data class Context(
        val stage: JudgingStage,
        val stages: List<JudgingStage>,
        val rounds: List<JudgingRound>,
        val siteId: UUID,
        val versionId: UUID,
        val categoryNumber: Int,
        val chosenEntryIds: Set<UUID>,
        val nonDisqualifiedEntries: Map<UUID, BeerEntry>,
        val allEntries: List<BeerEntry>,
    )

    fun validate(context: Context) {
        if (!context.nonDisqualifiedEntries.keys.containsAll(context.chosenEntryIds)) invalid("backendSelectCompetitionEntries")
        if (context.stage != JudgingStage.OVERALL_FINAL &&
            context.chosenEntryIds.any { entryId ->
                val (versionId, number) =
                    context.nonDisqualifiedEntries
                        .getValue(entryId)
                        .catalogStyle
                        .category()
                versionId != context.versionId || number != context.categoryNumber
            }
        ) {
            invalid("backendSelectSiteCategory")
        }

        val stagePosition = context.stages.indexOf(context.stage)
        if (stagePosition < 0) invalid("backendStageNotSelected")
        if (context.rounds.any { it.stage > context.stage }) conflict("backendLaterStageStarted")
        val current = context.rounds.filter { it.stage == context.stage }
        if (context.stage == JudgingStage.OVERALL_FINAL && current.isNotEmpty()) conflict("backendOverallFinalExists")
        if (context.stage == JudgingStage.CATEGORY_FINAL &&
            current.any { it.siteId == context.siteId }
        ) {
            conflict("backendCategoryFinalExists")
        }
        if (context.chosenEntryIds.any {
                it in
                    current
                        .flatMap { round ->
                            round.entryIds
                        }.toSet()
            }
        ) {
            invalid("backendEntryAlreadyScheduled")
        }

        if (stagePosition == 0 && context.stage != JudgingStage.PRELIMINARY) {
            val required =
                context.nonDisqualifiedEntries
                    .filterValues { entry ->
                        context.stage == JudgingStage.OVERALL_FINAL ||
                            entry.catalogStyle.category() == JudgingCategory(context.versionId, context.categoryNumber)
                    }.keys
            if (context.chosenEntryIds != required) invalid("backendFirstFinalNeedsAllEntries")
        } else if (stagePosition > 0) {
            val previous = context.rounds.filter { it.stage == context.stages[stagePosition - 1] }
            val first = context.rounds.filter { it.stage == context.stages.first() }
            if (previous.isEmpty() || context.rounds.any { (val stage, val closed) -> stage < context.stage && !closed } ||
                !first.flatMap { it.entryIds }.toSet().containsAll(context.nonDisqualifiedEntries.keys)
            ) {
                conflict("backendCompletePreviousStage")
            }
            if (stagePosition > 1) {
                val priorSites =
                    context.rounds
                        .filter { it.stage == context.stages[stagePosition - 2] }
                        .map { it.siteId }
                        .toSet()
                if (!previous.map { it.siteId }.toSet().containsAll(priorSites)) conflict("backendCompleteAllCategories")
            }
            val advanced = previous.flatMap { it.entryIds }.filter { it in context.nonDisqualifiedEntries.keys }.toSet()
            if (!advanced.containsAll(context.chosenEntryIds)) invalid("backendSelectCompletedEntries")
            val eligibility = JudgingEligibility(entries = context.allEntries, rounds = context.rounds)
            val scored =
                assignments
                    .findAllByRoundIdIn(previous.map { it.id }.toSet())
                    .filter { assignment ->
                        assignment.score != null &&
                            !eligibility.ineligibleForAssignment(
                                entryId = checkNotNull(assignment.entry.id),
                                roundId = assignment.roundId,
                                judgeId = checkNotNull(assignment.judge.id),
                            )
                    }.map { it.entry.id }
                    .toSet()
            if (!scored.containsAll(advanced)) conflict("backendPreviousScoresRequired")
        }
    }

    private fun invalid(key: String): Nothing = throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText(key))

    private fun conflict(key: String): Nothing = throw ResponseStatusException(HttpStatus.CONFLICT, backendText(key))
}
