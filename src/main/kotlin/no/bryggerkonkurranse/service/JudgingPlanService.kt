package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class JudgingPlanService(
    private val competitionService: CompetitionService,
    private val plan: JudgingPlanRepository,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val publications: CompetitionResultRepository,
) {
    private data class RoundCreationContext(
        val competitionId: UUID,
        val stage: JudgingStage,
        val stagePosition: Int,
        val stages: List<JudgingStage>,
        val rounds: List<JudgingRound>,
        val siteId: UUID,
        val versionId: UUID,
        val categoryNumber: Int,
        val chosenEntryIds: Set<UUID>,
        val nonDisqualifiedEntries: Map<UUID, BeerEntry>,
        val allEntries: List<BeerEntry>,
    )

    fun disqualify(
        competitionId: UUID,
        actorId: UUID,
        entryId: UUID,
        body: DisqualificationWrite,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        if (competition.judgingStarted) throw conflict(backendText("backendDisqualificationLocked"))
        val entry = entries.findByIdAndCompetitionId(entryId, competitionId) ?: throw notFound()
        val comment = body.comment.trim()
        if (comment.isEmpty()) throw invalid(backendText("backendExplainDisqualification"))
        entry.disqualificationComment = comment
        publications
            .findByCompetitionId(competitionId)
            ?.rows
            ?.firstOrNull { it.entryId == entryId }
            ?.disqualified = true
    }

    fun reinstate(
        competitionId: UUID,
        actorId: UUID,
        entryId: UUID,
    ) {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        if (competition.judgingStarted) throw conflict(backendText("backendDisqualificationLocked"))
        val entry = entries.findByIdAndCompetitionId(entryId, competitionId) ?: throw notFound()
        entry.disqualificationComment = null
        publications
            .findByCompetitionId(competitionId)
            ?.rows
            ?.firstOrNull { it.entryId == entryId }
            ?.disqualified = false
    }

    fun updateSite(
        competitionId: UUID,
        actorId: UUID,
        siteId: UUID,
        body: JudgingSiteWrite,
    ): JudgingSite {
        manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        val site = plan.sites(competitionId, activeOnly = true).firstOrNull { it.id == siteId } ?: throw notFound()
        val judgeIds = distinctIds(body.judgeIds)
        val judges = requireJudges(ids = judgeIds, competitionId = competitionId, requireActive = false)

        val openRounds =
            plan
                .rounds(competitionId)
                .filter { (val siteId1 = siteId, val closed) -> siteId1 == siteId && !closed }
                .map { it.id }
                .toSet()
        val activeJudges =
            assignments
                .findAllByEntryCompetitionId(competitionId)
                .filter { it.roundId in openRounds }
                .map { it.judge.id }
                .toSet()
        if (!judgeIds.containsAll(activeJudges)) {
            throw conflict(backendText("backendJudgeHasOpenAssignment"))
        }
        if (judges.any { it.id !in site.judgeIds && !it.judgeActive }) {
            throw invalid(backendText("backendSelectJudgesRole"))
        }
        plan.updateSite(siteId = siteId, name = body.name.trim(), judges = judgeIds)
        return site.copy(name = body.name.trim(), judgeIds = judgeIds.toList())
    }

    fun createRound(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingRoundWrite,
    ): JudgingRound {
        val competition = manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        plan.syncSites(competitionId)
        (val id, val versionId1 = versionId, val categoryNumber) =
            plan.sites(competitionId, activeOnly = true).firstOrNull { it.id == body.siteId }
                ?: throw notFound()
        val chosen = distinctIds(body.entryIds)
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val competitionEntries =
            allEntries.filter { it.disqualificationComment == null }.associateBy { entry -> checkNotNull(entry.id) { "Persisted competition entry must have an ID" } }
        val rounds = plan.rounds(competitionId)
        val stages = competition.stages()
        val context =
            RoundCreationContext(
                competitionId = competitionId,
                stage = body.stage,
                stagePosition = stages.indexOf(body.stage),
                stages = stages,
                rounds = rounds,
                siteId = id,
                versionId = versionId1,
                categoryNumber = categoryNumber,
                chosenEntryIds = chosen,
                nonDisqualifiedEntries = competitionEntries,
                allEntries = allEntries,
            )
        validateRoundEntries(context)
        validateRoundSequence(context)
        validateRoundCategory(context)
        competition.judgingStarted = true
        return JudgingRound(
            id = UUID.randomUUID(),
            siteId = id,
            stage = body.stage,
            name = body.name.trim(),
            closed = false,
            entryIds = chosen.toList(),
            panelJudgeIds = emptyList(),
        ).also(plan::insertRound)
    }

    private fun validateRoundEntries(context: RoundCreationContext) {
        if (!context.nonDisqualifiedEntries.keys.containsAll(context.chosenEntryIds)) {
            throw invalid(backendText("backendSelectCompetitionEntries"))
        }
    }

    private fun validateRoundCategory(context: RoundCreationContext) {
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
            throw invalid(backendText("backendSelectSiteCategory"))
        }
    }

    private fun validateRoundSequence(context: RoundCreationContext) {
        if (context.stagePosition < 0) throw invalid(backendText("backendStageNotSelected"))
        if (context.rounds.any { it.stage > context.stage }) throw conflict(backendText("backendLaterStageStarted"))
        val current = context.rounds.filter { it.stage == context.stage }
        validateNoRoundConflicts(context = context, currentStageRounds = current)
        when {
            context.stagePosition == 0 && context.stage != JudgingStage.PRELIMINARY -> validateFirstFinalEntries(context = context)
            context.stagePosition > 0 -> validateLaterStage(context = context)
        }
    }

    private fun validateNoRoundConflicts(
        context: RoundCreationContext,
        currentStageRounds: List<JudgingRound>,
    ) {
        if (context.stage == JudgingStage.OVERALL_FINAL && currentStageRounds.isNotEmpty()) {
            throw conflict(backendText("backendOverallFinalExists"))
        }
        if (context.stage == JudgingStage.CATEGORY_FINAL && currentStageRounds.any { it.siteId == context.siteId }) {
            throw conflict(backendText("backendCategoryFinalExists"))
        }
        val alreadyScheduled = currentStageRounds.flatMap { it.entryIds }.toSet()
        if (context.chosenEntryIds.any { it in alreadyScheduled }) {
            throw invalid(backendText("backendEntryAlreadyScheduled"))
        }
    }

    private fun validateFirstFinalEntries(context: RoundCreationContext) {
        val requiredEntries =
            context.nonDisqualifiedEntries.filterValues { entry ->
                context.stage == JudgingStage.OVERALL_FINAL ||
                    entry.catalogStyle.category() == JudgingCategory(versionId = context.versionId, number = context.categoryNumber)
            }
        if (context.chosenEntryIds != requiredEntries.keys) {
            throw invalid(backendText("backendFirstFinalNeedsAllEntries"))
        }
    }

    private fun validateLaterStage(context: RoundCreationContext) {
        val previousStageRounds = context.rounds.filter { it.stage == context.stages[context.stagePosition - 1] }
        validatePreviousStagesCompleted(context = context, previousStageRounds = previousStageRounds)
        validateEntriesAdvanced(context = context, previousStageRounds = previousStageRounds)
        validatePreviousStageScores(context = context, previousStageRounds = previousStageRounds)
    }

    private fun validatePreviousStagesCompleted(
        context: RoundCreationContext,
        previousStageRounds: List<JudgingRound>,
    ) {
        val firstStageRounds = context.rounds.filter { it.stage == context.stages.first() }
        if (previousStageRounds.isEmpty() || context.rounds.any { (val stage, val closed) -> stage < context.stage && !closed } ||
            !firstStageRounds.flatMap { it.entryIds }.toSet().containsAll(context.nonDisqualifiedEntries.keys)
        ) {
            throw conflict(backendText("backendCompletePreviousStage"))
        }
        if (context.stagePosition > 1) {
            val priorStageSites =
                context.rounds
                    .filter { it.stage == context.stages[context.stagePosition - 2] }
                    .map { it.siteId }
                    .toSet()
            if (!previousStageRounds.map { it.siteId }.toSet().containsAll(priorStageSites)) {
                throw conflict(backendText("backendCompleteAllCategories"))
            }
        }
    }

    private fun validateEntriesAdvanced(
        context: RoundCreationContext,
        previousStageRounds: List<JudgingRound>,
    ) {
        val advancedEntries = previousStageRounds.flatMap { it.entryIds }.filter { it in context.nonDisqualifiedEntries.keys }.toSet()
        if (!advancedEntries.containsAll(context.chosenEntryIds)) {
            throw invalid(backendText("backendSelectCompletedEntries"))
        }
    }

    private fun validatePreviousStageScores(
        context: RoundCreationContext,
        previousStageRounds: List<JudgingRound>,
    ) {
        val advancedEntries = previousStageRounds.flatMap { it.entryIds }.filter { it in context.nonDisqualifiedEntries.keys }.toSet()
        val eligibility = JudgingEligibility(entries = context.allEntries, rounds = context.rounds)
        val previousRoundIds = previousStageRounds.map { it.id }.toSet()
        val scoredEntries =
            assignments
                .findAllByEntryCompetitionId(context.competitionId)
                .filter { assignment ->
                    assignment.roundId in previousRoundIds && assignment.score != null &&
                        !eligibility
                            .ineligibleForAssignment(
                                entryId = checkNotNull(assignment.entry.id),
                                roundId = assignment.roundId,
                                judgeId = checkNotNull(assignment.judge.id),
                            )
                }.map { it.entry.id }
                .toSet()
        if (!scoredEntries.containsAll(advancedEntries)) {
            throw conflict(backendText("backendPreviousScoresRequired"))
        }
    }

    fun createPanel(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingPanelWrite,
    ): JudgingPanel {
        manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        val judgeIds = distinctIds(body.judgeIds)
        val name = body.name.trim()
        requireJudges(ids = judgeIds, competitionId = competitionId, minimum = 2)
        val existingSites = plan.sites(competitionId)
        (val id, val name1 = name) =
            if (body.siteId != null) {
                existingSites.firstOrNull { it.id == body.siteId } ?: throw notFound()
            } else {
                existingSites.firstOrNull() ?: plan.ensureSiteForPanel(competitionId)
                    ?: throw invalid(backendText("backendSelectSiteCategory"))
            }
        if (existingSites.isEmpty()) plan.updateSite(siteId = id, name = name1, judges = judgeIds.toSet())
        if (plan.panels(competitionId).any { it.name.equals(name, ignoreCase = true) }) {
            throw conflict(backendText("backendPanelNameTaken"))
        }
        return JudgingPanel(id = UUID.randomUUID(), siteId = id, name = name, judgeIds = judgeIds.toList())
            .also { plan.insertPanel(competitionId = competitionId, panel = it) }
    }

    fun updatePanel(
        competitionId: UUID,
        actorId: UUID,
        panelId: UUID,
        body: JudgingPanelWrite,
    ): JudgingPanel {
        manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        val current = plan.panels(competitionId).firstOrNull { it.id == panelId } ?: throw notFound()
        val requestedSiteId = body.siteId ?: current.siteId
        val site = requestedSiteId?.let { id -> plan.sites(competitionId).firstOrNull { it.id == id } ?: throw notFound() }
        val judgeIds = distinctIds(body.judgeIds)
        val judges = requireJudges(ids = judgeIds, competitionId = competitionId, minimum = 2, requireActive = false)
        if (judges.any { it.id !in current.judgeIds && !it.judgeActive }) {
            throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        }
        val name = body.name.trim()
        if (plan.panels(competitionId).any { (val id, val name1 = name) -> id != panelId && name1.equals(name, ignoreCase = true) }) {
            throw conflict(backendText("backendPanelNameTaken"))
        }
        return current.copy(siteId = site?.id, name = name, judgeIds = judgeIds.toList()).also(plan::updatePanel)
    }

    fun deletePanel(
        competitionId: UUID,
        actorId: UUID,
        panelId: UUID,
    ) {
        manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        if (plan.panels(competitionId).none { it.id == panelId }) throw notFound()
        plan.deletePanel(panelId)
    }

    fun assignPanel(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
        panelId: UUID,
    ) {
        manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        val rounds = plan.rounds(competitionId)
        (val siteId, val closed, val entryIds) = findRound(rounds = rounds, roundId = roundId)
        if (closed) throw conflict(backendText("backendRoundClosed"))

        val panel = plan.panels(competitionId).firstOrNull { it.id == panelId } ?: throw notFound()
        if (panel.siteId != null && panel.siteId != siteId) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        val judgeIds = panel.judgeIds.toSet()
        val site = plan.sites(competitionId).first { it.id == siteId }
        val judges = requireJudges(ids = judgeIds, competitionId = competitionId, minimum = 2, errorKey = "backendPanelNeedsTwoSiteJudges")
        if (!site.judgeIds.containsAll(judgeIds)) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))

        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val participants = allEntries.filter { it.id in entryIds && it.disqualificationComment == null }
        val eligibility = JudgingEligibility(entries = allEntries, rounds = rounds)
        if (participants.any { entry ->
                judgeIds.any { eligibility.ineligibleForAssignment(entryId = checkNotNull(entry.id), roundId = roundId, judgeId = it) }
            }
        ) {
            throw conflict(backendText("backendJudgeConflict"))
        }

        val current = assignments.findAllByEntryCompetitionId(competitionId).filter { it.roundId == roundId }
        val removed = current.filter { it.judge.id !in judgeIds }
        if (removed.any { it.score != null }) throw conflict(backendText("backendPanelHasReviews"))
        val existing = current.groupBy { it.entry.id }.mapValues { [_, reviews] -> reviews.map { it.judge.id }.toSet() }
        assignments.deleteAll(removed)
        assignments.saveAll(
            participants.flatMap { entry ->
                judges.filter { it.id !in existing[entry.id].orEmpty() }.map { judge ->
                    JudgingAssignment(entry = entry, judge = judge, roundId = roundId)
                }
            },
        )
        plan.registerJudgeNumbers(competitionId = competitionId, judgeIds = panel.judgeIds)
        plan.assignPanel(roundId = roundId, panel = panel)
    }

    fun deleteRound(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
    ) {
        manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireNotArchived(competitionId)
        (val id, val closed) = findRound(rounds = plan.rounds(competitionId), roundId = roundId)
        if (closed ||
            assignments
                .findAllByEntryCompetitionId(competitionId)
                .any { it.roundId == id && it.score != null }
        ) {
            throw conflict(backendText("backendOnlyUnscoredRoundsDeletable"))
        }
        plan.deleteRound(roundId)
        plan.syncSites(competitionId)
    }

    fun closeRound(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
    ) {
        manageableCompetition(competitionId = competitionId, actorId = actorId)
        requireJudging(competitionId)
        val rounds = plan.rounds(competitionId)
        (val id, val closed, val entryIds, val panelJudgeIds, val panelManaged) = findRound(rounds = rounds, roundId = roundId)
        if (closed) return
        val reviews = assignments.findAllByEntryCompetitionId(competitionId).filter { it.roundId == id }
        val activeEntryIds =
            entryIds.filter { id ->
                entries.findByIdAndCompetitionId(id, competitionId)?.disqualificationComment == null
            }
        val activeReviews = reviews.filter { it.entry.disqualificationComment == null }
        if (activeReviews.any { it.score == null } || !activeReviews.map { it.entry.id }.toSet().containsAll(activeEntryIds)) {
            throw conflict(backendText("backendRoundNeedsCompletedAssignments"))
        }
        if (panelManaged && activeEntryIds.isNotEmpty()) {
            val judgesByEntry = activeReviews.groupBy { it.entry.id }
            val panel = panelJudgeIds.toSet()
            if (panel.size < 2 ||
                activeEntryIds.any { id ->
                    judgesByEntry[id].orEmpty().map { it.judge.id }.toSet() != panel
                }
            ) {
                throw conflict(backendText("backendRoundNeedsCompletedAssignments"))
            }
        }
        val eligibility = JudgingEligibility(entries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds = rounds)
        if (activeReviews.any {
                eligibility
                    .ineligibleForAssignment(entryId = checkNotNull(it.entry.id), roundId = roundId, judgeId = checkNotNull(it.judge.id))
            }
        ) {
            throw conflict(backendText("backendRemoveIneligibleAssignments"))
        }
        plan.closeRound(roundId)
    }

    private fun distinctIds(ids: List<UUID>): Set<UUID> =
        ids.toSet().also {
            if (it.size != ids.size) throw invalid(backendText("backendDuplicateSelection"))
        }

    private fun findJudges(
        ids: Set<UUID>,
        competitionId: UUID,
    ): List<User> {
        if (ids.isEmpty()) return emptyList()
        val organizationId = competitionService.organizationId(competitionId) ?: return emptyList()
        return users.findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, organizationId, ids)
    }

    private fun requireJudges(
        ids: Set<UUID>,
        competitionId: UUID,
        minimum: Int = 0,
        errorKey: String = "backendSelectJudgesRole",
        requireActive: Boolean = true,
    ) = findJudges(ids = ids, competitionId = competitionId).also { judges ->
        if (ids.size < minimum || judges.size != ids.size) throw invalid(backendText(errorKey))
        if (requireActive && judges.any { !it.judgeActive }) throw invalid(backendText(errorKey))
    }

    private fun manageableCompetition(
        competitionId: UUID,
        actorId: UUID,
    ) = competitionService.manageableCompetition(id = competitionId, actorId = actorId)

    private fun requireJudging(competitionId: UUID) {
        competitionService.requireStatus(competitionId, CompetitionStatus.JUDGING)
    }

    private fun requireNotArchived(competitionId: UUID) {
        competitionService.requireStatus(
            competitionId,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )
    }

    private fun findRound(
        rounds: List<JudgingRound>,
        roundId: UUID,
    ) = rounds.firstOrNull { it.id == roundId } ?: throw notFound()

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message)

    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
