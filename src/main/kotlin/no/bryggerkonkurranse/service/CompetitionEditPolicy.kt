package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionStyleCategory
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Component
class CompetitionEditPolicy {
    fun requestedStages(body: CompetitionWrite): List<JudgingStage>? =
        body.judgingStages.takeIf { it.isNotEmpty() }?.let { stages ->
            if (stages != stages.distinct().sorted()) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidStages"))
            }
            stages
        }

    fun updateStagesIfNeeded(
        competition: Competition,
        rounds: List<JudgingRound>,
        stages: List<JudgingStage>,
        preliminary: Int,
        categoryFinal: Int,
        oldStages: List<JudgingStage>,
        oldPreliminary: Int,
        oldCategoryFinal: Int,
    ) {
        if (stages == oldStages && preliminary == oldPreliminary && categoryFinal == oldCategoryFinal) return
        if (rounds.isNotEmpty()) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStagesLocked"))
        competition.configureStages(stages = stages, preliminaryAdvances = preliminary, categoryFinalAdvances = categoryFinal)
    }

    fun validateEditableFields(
        competition: Competition,
        body: CompetitionWrite,
        selectedIds: Set<UUID?>,
        restrictions: Set<CompetitionStyleCategory>,
        stages: List<JudgingStage>,
        preliminary: Int,
        categoryFinal: Int,
        oldStages: List<JudgingStage>,
        oldPreliminary: Int,
        oldCategoryFinal: Int,
    ) {
        val currentVersionIds = competition.styleVersions.mapNotNull { it.id }.toSet()
        val unchangedCore =
            body.name == competition.name && body.eventDate == competition.eventDate &&
                body.description == competition.description && body.registrationDeadline == competition.registrationDeadline
        when (competition.status) {
            CompetitionStatus.PLANNING -> {
                Unit
            }

            CompetitionStatus.REGISTRATION -> {
                if (!unchangedCore || selectedIds != currentVersionIds || restrictions != competition.styleCategories) readOnly()
            }

            CompetitionStatus.JUDGING, CompetitionStatus.COMPLETED, CompetitionStatus.ARCHIVED -> {
                val unchanged =
                    unchangedCore && selectedIds == currentVersionIds && restrictions == competition.styleCategories &&
                        stages == oldStages && preliminary == oldPreliminary && categoryFinal == oldCategoryFinal &&
                        (body.shareCategoryReviews == null || body.shareCategoryReviews == competition.shareCategoryReviews) &&
                        (body.showJudgeNames == null || body.showJudgeNames == competition.showJudgeNames)
                if (!unchanged) readOnly()
            }
        }
    }

    private fun readOnly(): Nothing = throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionReadOnly"))
}
