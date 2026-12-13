package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.AssignJudge
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.model.EntryMeasurementsData
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.JudgeCriterion
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.JudgeReview
import no.bryggerkonkurranse.model.JudgeReviewWrite
import no.bryggerkonkurranse.model.JudgingEntry
import no.bryggerkonkurranse.model.JudgingJudge
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundInfo
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingWorkspace
import no.bryggerkonkurranse.model.OrganizerAssignment
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Service
@Transactional(readOnly = true)
class JudgingService(
    private val competitionService: CompetitionService,
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val publications: CompetitionResultRepository,
    private val users: UserRepository,
    private val plan: JudgingPlanRepository,
) {
    fun workspace(
        competitionId: UUID,
        actorId: UUID,
    ): JudgingWorkspace {
        val competition = competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val sites = plan.sites(competitionId)
        val rounds = plan.rounds(competitionId)
        val information = roundInfo(sites, rounds)
        val entriesInCompetition = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val eligibility = JudgingEligibility(entriesInCompetition, rounds)
        val judgeNumbers = plan.judgeNumbers(competitionId)
        val organizationId = competition.organization?.id
        val judges = organizationId?.let { users.findAllWithOrganizationRole(OrganizationRole.JUDGE, it) }.orEmpty().filter { it.judgeActive }.map { it.toJudge(judgeNumbers[it.id]) }
        val grouped = assignments.findAllByEntryCompetitionId(competitionId).groupBy { it.entry.id }
        val beers =
            entriesInCompetition.map { entry ->
                val entryId = checkNotNull(entry.id)
                JudgingEntry(
                    entryId,
                    entry.name,
                    entry.style.toModel(),
                    grouped[entryId]
                        .orEmpty()
                        .map { assignment ->
                            val ineligible =
                                eligibility.ineligibleForAssignment(
                                    entryId,
                                    assignment.roundId,
                                    checkNotNull(assignment.judge.id),
                                )
                            assignment.toOrganizerAssignment(information[assignment.roundId], ineligible, judgeNumbers[assignment.judge.id])
                        }.sortedBy { it.judge.name },
                    judges.map { it.id }.filter { it in eligibility.ineligibleForCategory(entry.catalogStyle.category()) },
                    entry.disqualificationComment,
                )
            }
        val roundsWithEligibility =
            rounds.map { round ->
                val ineligible = eligibility.ineligibleForOverallRound(round.id)
                round.copy(ineligibleJudgeIds = judges.map { it.id }.filter { it in ineligible })
            }
        val activeCategories = entriesInCompetition.map { it.catalogStyle.category() }.toSet()
        val (activeSites, inactiveSites) =
            sites.partition {
                JudgingCategory(it.versionId, it.categoryNumber) in activeCategories
            }
        val roundSiteIds = rounds.map { it.siteId }.toSet()
        return JudgingWorkspace(
            judges,
            beers,
            activeSites,
            roundsWithEligibility,
            inactiveSites.filter { it.id in roundSiteIds },
            !competition.judgingStarted,
            plan.panels(competitionId),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun assign(
        competitionId: UUID,
        actorId: UUID,
        body: AssignJudge,
    ): OrganizerAssignment {
        competitionService.manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        val entry = entries.findByIdAndCompetitionId(body.entryId, competitionId) ?: throw notFound()
        val rounds = plan.rounds(competitionId)
        val round = rounds.firstOrNull { it.id == body.roundId } ?: throw notFound()
        val site = plan.sites(competitionId).first { it.id == round.siteId }
        if (round.closed) throw closed()
        if (round.panelManaged) throw panelManaged()
        if (body.entryId !in round.entryIds || body.judgeId !in site.judgeIds) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendAssignmentNeedsRoundSite"))
        }
        val judge = users.findById(body.judgeId).orElse(null)
        if (judge == null || (!judge.isMaster() && judge.organizations.none { it.organization.id == competitionService.organizationId(competitionId) && it.role == OrganizationRole.JUDGE }) || !judge.judgeActive) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendSelectJudgeRole"))
        }
        val eligibility = eligibility(competitionId, rounds)
        if (eligibility.ineligibleForAssignment(body.entryId, round.id, body.judgeId)) throw conflictOfInterest()
        if (assignments.existsByRoundIdAndEntryIdAndJudgeId(round.id, body.entryId, body.judgeId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeAlreadyAssigned"))
        }
        plan.registerJudgeNumbers(competitionId, listOf(body.judgeId))
        return assignments
            .saveAndFlush(JudgingAssignment(entry, judge, round.id))
            .toOrganizerAssignment(
                JudgingRoundInfo(round.id, round.name, site.name, round.stage, round.closed),
                false,
                plan.judgeNumbers(competitionId)[body.judgeId],
            )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun remove(
        competitionId: UUID,
        actorId: UUID,
        assignmentId: UUID,
    ) {
        competitionService.manageableCompetition(competitionId, actorId)
        requireNotArchived(competitionId)
        val assignment = assignments.findByIdAndEntryCompetitionId(assignmentId, competitionId) ?: throw notFound()
        val round = plan.rounds(competitionId).firstOrNull { it.id == assignment.roundId }
        if (round?.closed == true) throw closed()
        if (round?.panelManaged == true) throw panelManaged()
        assignments.delete(assignment)
    }

    fun assignedBeers(
        competitionId: UUID,
        judgeId: UUID,
    ): List<JudgeAssignment> {
        val judge = requireJudge(users.findById(judgeId).orElse(null), competitionId)
        val qualifications = judge.effectiveJudgeQualifications()
        if (!competitions.existsById(competitionId)) throw notFound()
        val rounds = plan.rounds(competitionId)
        val information = roundInfo(plan.sites(competitionId), rounds)
        val eligibility = eligibility(competitionId, rounds)
        val assigned =
            assignments
                .findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, judgeId)
                .filterNot {
                    it.entry.disqualificationComment != null ||
                        eligibility.ineligibleForAssignment(checkNotNull(it.entry.id), it.roundId, judgeId)
                }
        val judgeNumber = plan.judgeNumbers(competitionId)[judgeId]
        return assigned.map { assignment ->
            assignment.toJudgeAssignment(
                information[assignment.roundId],
                assignment.entry.judgingProfileStyle(),
                qualifications,
                judgeNumber,
            )
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun review(
        competitionId: UUID,
        judgeId: UUID,
        assignmentId: UUID,
        body: JudgeReviewWrite,
    ): JudgeAssignment {
        val judge = requireJudge(users.lockById(judgeId), competitionId)
        competitions.lockById(competitionId) ?: throw notFound()
        competitionService.requireStatus(competitionId, CompetitionStatus.JUDGING)
        val assignment =
            assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId)
                ?: throw notFound()
        if (assignment.entry.disqualificationComment != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntryDisqualified"))
        }
        val rounds = plan.rounds(competitionId)
        val round = roundInfo(plan.sites(competitionId), rounds)[assignment.roundId]
        if (round?.closed == true) throw closed()
        if (eligibility(competitionId, rounds).ineligibleForAssignment(checkNotNull(assignment.entry.id), assignment.roundId, judgeId)) {
            throw conflictOfInterest()
        }
        val date = body.date ?: assignment.sheet?.date ?: assignment.reviewDate ?: LocalDate.now(ZoneId.of("Europe/Oslo"))
        val sheet = body.sheet
        if (assignment.entry.beverageType == BeverageType.BEER) {
            if (sheet == null || body.score != null) throw invalidSheet(backendText("backendCompleteBeerSheet"))
            if (sheet.qualification !in judge.effectiveJudgeQualifications()) {
                throw invalidSheet(backendText("backendSelectProfileQualification"))
            }
            assignment.score = criterionScore(sheet.aroma, 15, "aroma") +
                criterionScore(sheet.appearance, 5, "appearance", requiresDeduction = false) +
                criterionScore(sheet.flavor, 25, "flavor") +
                criterionScore(sheet.mouthfeel, 5, "mouthfeel", requiresDeduction = false)
            assignment.sheet = CompletedJudgeSheet(sheet, date)
        } else {
            if (sheet != null) throw invalidSheet(backendText("backendSheetOnlyForBeer"))
            assignment.score = body.score?.wholeScore() ?: throw invalidSheet(backendText("backendEnterScore"))
            assignment.reviewDate = date
        }
        assignment.feedback = body.feedback?.trim()?.takeIf { it.isNotEmpty() }
        val profile = assignment.entry.judgingProfileStyle()
        return assignment.toJudgeAssignment(
            round,
            profile,
            judge.effectiveJudgeQualifications(),
            plan.judgeNumbers(competitionId)[judgeId],
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun disqualify(
        competitionId: UUID,
        judgeId: UUID,
        assignmentId: UUID,
        body: DisqualificationWrite,
    ) {
        requireJudge(users.lockById(judgeId), competitionId)
        competitions.lockById(competitionId) ?: throw notFound()
        competitionService.requireStatus(competitionId, CompetitionStatus.JUDGING)
        val assignment =
            assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId)
                ?: throw notFound()
        val rounds = plan.rounds(competitionId)
        val round = rounds.firstOrNull { it.id == assignment.roundId } ?: throw notFound()
        if (round.closed) throw closed()
        if (eligibility(competitionId, rounds).ineligibleForAssignment(
                checkNotNull(assignment.entry.id),
                assignment.roundId,
                judgeId,
            )
        ) {
            throw conflictOfInterest()
        }
        if (assignment.entry.disqualificationComment != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntryAlreadyDisqualified"))
        }
        val comment = body.comment.trim()
        if (comment.isEmpty()) throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendDisqualificationReasonRequired"))
        assignment.entry.disqualificationComment = comment
        publications
            .findByCompetitionId(competitionId)
            ?.rows
            ?.firstOrNull { it.entryId == assignment.entry.id }
            ?.disqualified = true
    }

    private fun criterionScore(
        criterion: JudgeCriterion,
        maximum: Int,
        labelKey: String,
        requiresDeduction: Boolean = true,
    ): Int {
        val label = backendText(labelKey).lowercase(java.util.Locale.ROOT)
        val score =
            criterion.score?.wholeScore()
                ?: throw invalidSheet(backendText("backendCriterionScoreRequired", "criterion" to label))
        if (score !in 0..maximum) {
            throw invalidSheet(
                backendText("backendCriterionScoreRange", "maximum" to maximum.toString(), "criterion" to label),
            )
        }
        if (requiresDeduction && score < maximum && criterion.deduction.isNullOrBlank()) {
            throw invalidSheet(backendText("backendCriterionDeduction", "criterion" to label))
        }
        return score
    }

    private fun Double.wholeScore(): Int? = toInt().takeIf { it in 0..50 && it.toDouble() == this }

    private fun invalidSheet(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)

    private fun requireJudge(user: User?, competitionId: UUID): User {
        if (user == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (competitionService.isOrganizationLocked(competitionId)) throw notFound()
        if (!user.isMaster() && user.organizations.none { it.organization.id == competitionService.organizationId(competitionId) && it.role == OrganizationRole.JUDGE }) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        return user
    }

    private fun User.toJudge(number: Int?) = JudgingJudge(checkNotNull(id), displayName, number)

    private fun JudgingAssignment.review() = score?.let { JudgeReview(it, feedback, sheet, sheet?.date ?: reviewDate) }

    private fun JudgingAssignment.toOrganizerAssignment(
        round: JudgingRoundInfo?,
        ineligible: Boolean,
        judgeNumber: Int?,
    ) = OrganizerAssignment(checkNotNull(id), judge.toJudge(judgeNumber), ineligible, review(), round)

    private fun BeerEntry.judgingProfileStyle(): BeerStyle? {
        if (beverageType != BeverageType.BEER) return null
        val baseField =
            catalogStyle.entryFields.firstOrNull {
                it.type == StyleEntryFieldType.BASE_STYLE && it.label.trim().equals("Grunnleggende stil", ignoreCase = true)
            }
        return fieldValues.firstOrNull { it.fieldId == baseField?.id }?.baseStyle ?: catalogStyle
    }

    private fun JudgingAssignment.toJudgeAssignment(
        round: JudgingRoundInfo?,
        profileStyle: BeerStyle?,
        qualifications: List<JudgeQualification>,
        judgeNumber: Int?,
    ) = JudgeAssignment(
        checkNotNull(id),
        checkNotNull(entry.id),
        entry.style.toModel(),
        review(),
        round,
        entry.beverageType,
        if (entry.competition.showJudgeNames) {
            judge.displayName
        } else {
            backendText("backendPdfAnonymous", "number" to formatJudgeNumber(checkNotNull(judgeNumber)))
        },
        qualifications,
        profileStyle?.profile?.toData(),
        profileStyle?.let { "${styleCode(it.category.number, it.code)} ${it.name}" },
        entry.measurements?.let {
            EntryMeasurementsData(it.abv, it.ibu, it.ebc, it.brewDate, it.productionDate, it.sweetness, it.carbonation)
        },
        entry.submittedFields(),
        entry.disqualificationComment,
    )

    private fun roundInfo(
        sites: List<JudgingSite>,
        rounds: List<JudgingRound>,
    ): Map<UUID, JudgingRoundInfo> {
        val sitesById = sites.associateBy { it.id }
        return rounds.associate { round ->
            round.id to JudgingRoundInfo(round.id, round.name, sitesById.getValue(round.siteId).name, round.stage, round.closed)
        }
    }

    private fun eligibility(
        competitionId: UUID,
        rounds: List<JudgingRound>,
    ) = JudgingEligibility(entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds)

    private fun conflictOfInterest() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeConflict"))

    private fun panelManaged() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendPanelManaged"))

    private fun closed() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))

    private fun requireNotArchived(competitionId: UUID) =
        competitionService.requireStatus(
            competitionId,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
