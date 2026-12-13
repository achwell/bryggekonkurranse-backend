package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.configuration.backendText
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
import no.bryggerkonkurranse.model.Role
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
    fun disqualify(
        competitionId: UUID,
        actorId: UUID,
        entryId: UUID,
        body: DisqualificationWrite,
    ) {
        val competition = manageableCompetition(competitionId, actorId)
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
        val competition = manageableCompetition(competitionId, actorId)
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
        manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        val site = plan.sites(competitionId, activeOnly = true).firstOrNull { it.id == siteId } ?: throw notFound()
        val judgeIds = distinctIds(body.judgeIds)
        val judges = requireJudges(judgeIds, competitionId, requireActive = false)

        val openRounds =
            plan
                .rounds(competitionId)
                .filter { it.siteId == siteId && !it.closed }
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
        plan.updateSite(siteId, body.name.trim(), judgeIds)
        return site.copy(name = body.name.trim(), judgeIds = judgeIds.toList())
    }

    fun createRound(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingRoundWrite,
    ): JudgingRound {
        val competition = manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        plan.syncSites(competitionId)
        val site = plan.sites(competitionId, activeOnly = true).firstOrNull { it.id == body.siteId } ?: throw notFound()
        val chosen = distinctIds(body.entryIds)
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val competitionEntries = allEntries.filter { it.disqualificationComment == null }.associateBy { it.id }
        if (!competitionEntries.keys.containsAll(chosen)) throw invalid(backendText("backendSelectCompetitionEntries"))
        val rounds = plan.rounds(competitionId)
        val stages = competition.stages()
        val stageIndex = stages.indexOf(body.stage)
        if (stageIndex < 0) throw invalid(backendText("backendStageNotSelected"))
        if (rounds.any { it.stage > body.stage }) throw conflict(backendText("backendLaterStageStarted"))
        val current = rounds.filter { it.stage == body.stage }
        if (body.stage == JudgingStage.OVERALL_FINAL && current.isNotEmpty()) {
            throw conflict(backendText("backendOverallFinalExists"))
        }
        if (body.stage == JudgingStage.CATEGORY_FINAL && current.any { it.siteId == site.id }) {
            throw conflict(backendText("backendCategoryFinalExists"))
        }
        val alreadyScheduled = current.flatMap { it.entryIds }.toSet()
        if (chosen.any { it in alreadyScheduled }) throw invalid(backendText("backendEntryAlreadyScheduled"))
        if (body.stage != JudgingStage.OVERALL_FINAL &&
            chosen.any { id ->
                val style = competitionEntries.getValue(id).catalogStyle.category()
                style.versionId != site.versionId || style.number != site.categoryNumber
            }
        ) {
            throw invalid(backendText("backendSelectSiteCategory"))
        }

        if (stageIndex == 0 && body.stage != JudgingStage.PRELIMINARY) {
            val required =
                competitionEntries
                    .filterValues { entry ->
                        body.stage == JudgingStage.OVERALL_FINAL ||
                            entry.catalogStyle.category() == JudgingCategory(site.versionId, site.categoryNumber)
                    }.keys
            if (chosen != required) throw invalid(backendText("backendFirstFinalNeedsAllEntries"))
        } else if (stageIndex > 0) {
            val first = rounds.filter { it.stage == stages.first() }
            val previous = rounds.filter { it.stage == stages[stageIndex - 1] }
            if (previous.isEmpty() || rounds.any { it.stage < body.stage && !it.closed } ||
                !first.flatMap { it.entryIds }.toSet().containsAll(competitionEntries.keys)
            ) {
                throw conflict(backendText("backendCompletePreviousStage"))
            }
            if (stageIndex > 1) {
                val priorSites = rounds.filter { it.stage == stages[stageIndex - 2] }.map { it.siteId }.toSet()
                if (!previous.map { it.siteId }.toSet().containsAll(priorSites)) {
                    throw conflict(backendText("backendCompleteAllCategories"))
                }
            }
            val eligible = previous.flatMap { it.entryIds }.filter { it in competitionEntries }.toSet()
            if (!eligible.containsAll(chosen)) throw invalid(backendText("backendSelectCompletedEntries"))
            val reviews = assignments.findAllByEntryCompetitionId(competitionId)
            val eligibility = JudgingEligibility(allEntries, rounds)
            val previousIds = previous.map { it.id }.toSet()
            val scored =
                reviews
                    .filter {
                        it.roundId in previousIds && it.score != null &&
                            !eligibility.ineligibleForAssignment(checkNotNull(it.entry.id), it.roundId, checkNotNull(it.judge.id))
                    }.map { it.entry.id }
                    .toSet()
            if (!scored.containsAll(eligible)) throw conflict(backendText("backendPreviousScoresRequired"))
        }
        competition.judgingStarted = true
        return JudgingRound(UUID.randomUUID(), site.id, body.stage, body.name.trim(), false, chosen.toList(), panelJudgeIds = emptyList())
            .also(plan::insertRound)
    }

    fun createPanel(
        competitionId: UUID,
        actorId: UUID,
        body: JudgingPanelWrite,
    ): JudgingPanel {
        manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        val judgeIds = distinctIds(body.judgeIds)
        val name = body.name.trim()
        requireJudges(judgeIds, competitionId, minimum = 2)
        val existingSites = plan.sites(competitionId)
        val site =
            if (body.siteId != null) {
                existingSites.firstOrNull { it.id == body.siteId } ?: throw notFound()
            } else {
                existingSites.firstOrNull() ?: plan.ensureSiteForPanel(competitionId)
                    ?: throw invalid(backendText("backendSelectSiteCategory"))
            }
        if (existingSites.isEmpty()) plan.updateSite(site.id, site.name, judgeIds.toSet())
        if (plan.panels(competitionId).any { it.name.equals(name, ignoreCase = true) }) {
            throw conflict(backendText("backendPanelNameTaken"))
        }
        return JudgingPanel(UUID.randomUUID(), site.id, name, judgeIds.toList()).also { plan.insertPanel(competitionId, it) }
    }

    fun updatePanel(
        competitionId: UUID,
        actorId: UUID,
        panelId: UUID,
        body: JudgingPanelWrite,
    ): JudgingPanel {
        manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        val current = plan.panels(competitionId).firstOrNull { it.id == panelId } ?: throw notFound()
        val requestedSiteId = body.siteId ?: current.siteId
        val site = requestedSiteId?.let { id -> plan.sites(competitionId).firstOrNull { it.id == id } ?: throw notFound() }
        val judgeIds = distinctIds(body.judgeIds)
        val judges = requireJudges(judgeIds, competitionId, minimum = 2, requireActive = false)
        if (judges.any { it.id !in current.judgeIds && !it.judgeActive }) {
            throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        }
        val name = body.name.trim()
        if (plan.panels(competitionId).any { it.id != panelId && it.name.equals(name, ignoreCase = true) }) {
            throw conflict(backendText("backendPanelNameTaken"))
        }
        return current.copy(siteId = site?.id, name = name, judgeIds = judgeIds.toList()).also(plan::updatePanel)
    }

    fun deletePanel(
        competitionId: UUID,
        actorId: UUID,
        panelId: UUID,
    ) {
        manageableCompetition(competitionId, actorId)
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
        manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        val rounds = plan.rounds(competitionId)
        val round = findRound(rounds, roundId)
        if (round.closed) throw conflict(backendText("backendRoundClosed"))

        val panel = plan.panels(competitionId).firstOrNull { it.id == panelId } ?: throw notFound()
        if (panel.siteId != null && panel.siteId != round.siteId) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))
        val judgeIds = panel.judgeIds.toSet()
        val site = plan.sites(competitionId).first { it.id == round.siteId }
        val judges = requireJudges(judgeIds, competitionId, minimum = 2, errorKey = "backendPanelNeedsTwoSiteJudges")
        if (!site.judgeIds.containsAll(judgeIds)) throw invalid(backendText("backendPanelNeedsTwoSiteJudges"))

        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val participants = allEntries.filter { it.id in round.entryIds && it.disqualificationComment == null }
        val eligibility = JudgingEligibility(allEntries, rounds)
        if (participants.any { entry ->
                judgeIds.any { eligibility.ineligibleForAssignment(checkNotNull(entry.id), roundId, it) }
            }
        ) {
            throw conflict(backendText("backendJudgeConflict"))
        }

        val current = assignments.findAllByEntryCompetitionId(competitionId).filter { it.roundId == roundId }
        val removed = current.filter { it.judge.id !in judgeIds }
        if (removed.any { it.score != null }) throw conflict(backendText("backendPanelHasReviews"))
        val existing = current.groupBy { it.entry.id }.mapValues { (_, reviews) -> reviews.map { it.judge.id }.toSet() }
        assignments.deleteAll(removed)
        assignments.saveAll(
            participants.flatMap { entry ->
                judges.filter { it.id !in existing[entry.id].orEmpty() }.map { JudgingAssignment(entry, it, roundId) }
            },
        )
        plan.registerJudgeNumbers(competitionId, panel.judgeIds)
        plan.assignPanel(roundId, panel)
    }

    fun deleteRound(
        competitionId: UUID,
        actorId: UUID,
        roundId: UUID,
    ) {
        manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        val round = findRound(plan.rounds(competitionId), roundId)
        if (round.closed ||
            assignments
                .findAllByEntryCompetitionId(competitionId)
                .any { it.roundId == round.id && it.score != null }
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
        manageableCompetition(competitionId, actorId)
        requireJudging(competitionId)
        val rounds = plan.rounds(competitionId)
        val round = findRound(rounds, roundId)
        if (round.closed) return
        val reviews = assignments.findAllByEntryCompetitionId(competitionId).filter { it.roundId == round.id }
        val activeEntryIds =
            round.entryIds.filter { id ->
                entries.findByIdAndCompetitionId(id, competitionId)?.disqualificationComment == null
            }
        val activeReviews = reviews.filter { it.entry.disqualificationComment == null }
        if (activeReviews.any { it.score == null } || !activeReviews.map { it.entry.id }.toSet().containsAll(activeEntryIds)) {
            throw conflict(backendText("backendRoundNeedsCompletedAssignments"))
        }
        if (round.panelManaged && activeEntryIds.isNotEmpty()) {
            val judgesByEntry = activeReviews.groupBy { it.entry.id }
            val panel = round.panelJudgeIds.toSet()
            if (panel.size < 2 ||
                activeEntryIds.any { id ->
                    judgesByEntry[id].orEmpty().map { it.judge.id }.toSet() != panel
                }
            ) {
                throw conflict(backendText("backendRoundNeedsCompletedAssignments"))
            }
        }
        val eligibility = JudgingEligibility(entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds)
        if (activeReviews.any { eligibility.ineligibleForAssignment(checkNotNull(it.entry.id), roundId, checkNotNull(it.judge.id)) }) {
            throw conflict(backendText("backendRemoveIneligibleAssignments"))
        }
        plan.closeRound(roundId)
    }

    private fun distinctIds(ids: List<UUID>): Set<UUID> =
        ids.toSet().also {
            if (it.size != ids.size) throw invalid(backendText("backendDuplicateSelection"))
        }

    private fun findJudges(ids: Set<UUID>, competitionId: UUID): List<User> {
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
    ) = findJudges(ids, competitionId).also { judges ->
        if (ids.size < minimum || judges.size != ids.size) throw invalid(backendText(errorKey))
        if (requireActive && judges.any { !it.judgeActive }) throw invalid(backendText(errorKey))
    }

    private fun manageableCompetition(
        competitionId: UUID,
        actorId: UUID,
    ) = competitionService.manageableCompetition(competitionId, actorId)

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
