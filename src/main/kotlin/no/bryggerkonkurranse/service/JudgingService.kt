package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.Competition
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
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.OrganizerAssignment
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.data.domain.PageRequest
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
        val competition = competitionService.manageableCompetition(id = competitionId, actorId = actorId, lock = false)
        val sites = plan.sites(competitionId)
        val rounds = plan.rounds(competitionId)
        val information = roundInfo(sites = sites, rounds = rounds)
        val entriesInCompetition = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val eligibility = JudgingEligibility(entries = entriesInCompetition, rounds = rounds)
        val judgeNumbers = plan.judgeNumbers(competitionId)
        val organizationId = competition.organization?.id
        val judges =
            organizationId
                ?.let { users.findAllWithOrganizationRole(OrganizationRole.JUDGE, it) }
                .orEmpty()
                .filter { it.judgeActive }
                .map { it.toJudge(number = judgeNumbers[it.id]) }
        val grouped = assignments.findAllByEntryCompetitionId(competitionId).groupBy { it.entry.id }
        val beers =
            entriesInCompetition.map { entry ->
                val entryId = checkNotNull(entry.id)
                JudgingEntry(
                    id = entryId,
                    name = entry.name,
                    style = entry.style.toModel(),
                    assignments =
                        grouped[entryId]
                            .orEmpty()
                            .map { assignment ->
                                val ineligible =
                                    eligibility.ineligibleForAssignment(
                                        entryId = entryId,
                                        roundId = assignment.roundId,
                                        judgeId = checkNotNull(assignment.judge.id),
                                    )
                                assignment.toOrganizerAssignment(
                                    round = information[assignment.roundId],
                                    ineligible = ineligible,
                                    judgeNumber = judgeNumbers[assignment.judge.id],
                                )
                            }.sortedBy { it.judge.name },
                    ineligibleJudgeIds =
                        judges.map { it.id }.filter {
                            it in eligibility.ineligibleForCategory(entry.catalogStyle.category())
                        },
                    disqualificationComment = entry.disqualificationComment,
                )
            }
        val roundsWithEligibility =
            rounds.map { round ->
                val ineligible = eligibility.ineligibleForOverallRound(round.id)
                round.copy(ineligibleJudgeIds = judges.map { it.id }.filter { it in ineligible })
            }
        val activeCategories = entriesInCompetition.map { it.catalogStyle.category() }.toSet()
        val [activeSites, inactiveSites] =
            sites.partition { (val versionId, val categoryNumber) ->
                JudgingCategory(versionId = versionId, number = categoryNumber) in activeCategories
            }
        val roundSiteIds = rounds.map { it.siteId }.toSet()
        return JudgingWorkspace(
            judges = judges,
            entries = beers,
            sites = activeSites,
            rounds = roundsWithEligibility,
            historicalSites = inactiveSites.filter { it.id in roundSiteIds },
            disqualificationAllowed = !competition.judgingStarted,
            panels = plan.panels(competitionId),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun assign(
        competitionId: UUID,
        actorId: UUID,
        body: AssignJudge,
    ): OrganizerAssignment {
        val competition = competitionService.manageableCompetition(id = competitionId, actorId = actorId)
        requireNotArchived(competition)
        val rounds = plan.rounds(competitionId, includePanelMembers = false)
        (val id, val siteId, val stage, val name1 = name, val closed, val entryIds, val panelManaged) =
            rounds.firstOrNull { it.id == body.roundId }
                ?: throw notFound()
        (val name, val judgeIds) = plan.site(competitionId = competitionId, siteId = siteId) ?: throw notFound()
        if (closed) throw closed()
        if (panelManaged) throw panelManaged()
        if (body.entryId !in entryIds || body.judgeId !in judgeIds) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendAssignmentNeedsRoundSite"))
        }
        val judge = users.findWithRolesAndOrganizationsById(body.judgeId)
        if (judge == null ||
            (
                !judge.isMaster() &&
                    judge.organizations.none {
                        it.organization.id == competition.organization?.id && it.role == OrganizationRole.JUDGE
                    }
            ) ||
            !judge.judgeActive
        ) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendSelectJudgeRole"))
        }
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val entry = allEntries.firstOrNull { it.id == body.entryId } ?: throw notFound()
        val eligibility = JudgingEligibility(entries = allEntries, rounds = rounds)
        if (eligibility.ineligibleForAssignment(entryId = body.entryId, roundId = id, judgeId = body.judgeId)) throw conflictOfInterest()
        if (assignments.existsByRoundIdAndEntryIdAndJudgeId(id, body.entryId, body.judgeId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeAlreadyAssigned"))
        }
        val judgeNumbers = plan.registerJudgeNumbers(competitionId = competitionId, judgeIds = listOf(body.judgeId))
        return assignments
            .saveAndFlush(JudgingAssignment(entry = entry, judge = judge, roundId = id))
            .toOrganizerAssignment(
                round = JudgingRoundInfo(id = id, name = name1, siteName = name, stage = stage, closed = false),
                ineligible = false,
                judgeNumber = judgeNumbers[body.judgeId],
            )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun remove(
        competitionId: UUID,
        actorId: UUID,
        assignmentId: UUID,
    ) {
        val competition = competitionService.manageableCompetition(id = competitionId, actorId = actorId)
        competitionService.requireCompetitionStatus(
            competition,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )
        val assignment = assignments.findByIdAndEntryCompetitionId(assignmentId, competitionId) ?: throw notFound()
        val round = plan.roundPolicy(competitionId = competitionId, roundId = assignment.roundId)
        if (round?.closed == true) throw closed()
        if (round?.panelManaged == true) throw panelManaged()
        assignments.delete(assignment)
    }

    fun assignedBeers(
        competitionId: UUID,
        judgeId: UUID,
    ): List<JudgeAssignment> {
        val judge = requireJudge(user = users.findForJudgingAssignmentsById(judgeId), competitionId = competitionId)
        val qualifications = judge.effectiveJudgeQualifications()
        val roundDetails = plan.roundsWithSiteNames(competitionId)
        val rounds = roundDetails.map { it.round }
        val information = roundInfo(roundDetails)
        val eligibility = eligibility(competitionId = competitionId, rounds = rounds)
        val assigned =
            assignments
                .findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, judgeId)
                .filterNot {
                    it.entry.disqualificationComment != null ||
                        eligibility.ineligibleForAssignment(
                            entryId = checkNotNull(it.entry.id),
                            roundId = it.roundId,
                            judgeId = judgeId,
                        )
                }
        val judgeNumber = plan.judgeNumber(competitionId = competitionId, judgeId = judgeId)
        return assigned.map { assignment ->
            assignment.toJudgeAssignment(
                information[assignment.roundId],
                assignment.entry.judgingProfileStyle(),
                qualifications,
                judgeNumber,
            )
        }
    }

    fun assignedBeersPage(
        competitionId: UUID,
        judgeId: UUID,
        query: ListPageQuery,
    ): PagedList<JudgeAssignment> {
        val judge = requireJudge(user = users.findForJudgingAssignmentsById(judgeId), competitionId = competitionId)
        val page = assignments.findEligibleAssignmentIds(
            competitionId = competitionId,
            judgeId = judgeId,
            search = query.search.trim(),
            descending = query.direction.equals("desc", ignoreCase = true),
            pageable = PageRequest.of(query.page.coerceAtLeast(0), query.size.coerceIn(1, 100)),
        )
        val assignmentIds = page.content.map(UUID::fromString)
        if (assignmentIds.isEmpty()) {
            return PagedList(emptyList(), page.number, page.size, page.totalElements, page.totalPages)
        }
        val byId = assignments.findAllWithDetailsByIdIn(assignmentIds).associateBy { checkNotNull(it.id) }
        val information = plan.roundInfos(competitionId, byId.values.map { it.roundId }.toSet())
        val judgeNumber = plan.judgeNumber(competitionId = competitionId, judgeId = judgeId)
        val qualifications = judge.effectiveJudgeQualifications()
        return PagedList(
            items = assignmentIds.mapNotNull(byId::get).map { assignment ->
                assignment.toJudgeAssignment(
                    information[assignment.roundId],
                    assignment.entry.judgingProfileStyle(),
                    qualifications,
                    judgeNumber,
                )
            },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun review(
        competitionId: UUID,
        judgeId: UUID,
        assignmentId: UUID,
        body: JudgeReviewWrite,
    ): JudgeAssignment {
        val judge = users.lockForJudgingReviewById(judgeId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.lockByIdWithOrganization(competitionId) ?: throw notFound()
        requireJudge(user = judge, competition = competition)
        competitionService.requireCompetitionStatus(competition, CompetitionStatus.JUDGING)
        val assignment =
            assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId)
                ?: throw notFound()
        if (assignment.entry.disqualificationComment != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntryDisqualified"))
        }
        val round = plan.roundInfo(competitionId = competitionId, roundId = assignment.roundId)
        if (round?.closed == true) throw closed()
        if (plan.judgeHasConflictOfInterest(
                competitionId = competitionId,
                roundId = assignment.roundId,
                entryId = checkNotNull(assignment.entry.id),
                judgeId = judgeId,
            )
        ) {
            throw conflictOfInterest()
        }
        val date = body.date ?: assignment.sheet?.date ?: assignment.reviewDate ?: LocalDate.now(ZoneId.of("Europe/Oslo"))
        val sheet = body.sheet
        if (assignment.entry.beverageType == BeverageType.BEER) {
            if (sheet == null || body.score != null) throw invalidSheet(backendText("backendCompleteBeerSheet"))
            if (sheet.qualification !in judge.effectiveJudgeQualifications()) {
                throw invalidSheet(backendText("backendSelectProfileQualification"))
            }
            assignment.score = criterionScore(criterion = sheet.aroma, maximum = 15, labelKey = "aroma") +
                criterionScore(criterion = sheet.appearance, maximum = 5, labelKey = "appearance", requiresDeduction = false) +
                criterionScore(criterion = sheet.flavor, maximum = 25, labelKey = "flavor") +
                criterionScore(criterion = sheet.mouthfeel, maximum = 5, labelKey = "mouthfeel", requiresDeduction = false)
            assignment.sheet = CompletedJudgeSheet(assessment = sheet, date = date)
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
            plan.judgeNumber(competitionId = competitionId, judgeId = judgeId),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun disqualify(
        competitionId: UUID,
        judgeId: UUID,
        assignmentId: UUID,
        body: DisqualificationWrite,
    ) {
        val judge = users.lockWithRolesAndOrganizationsById(judgeId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.lockByIdWithOrganization(competitionId) ?: throw notFound()
        requireJudge(user = judge, competition = competition)
        competitionService.requireCompetitionStatus(competition, CompetitionStatus.JUDGING)
        val assignment =
            assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId)
                ?: throw notFound()
        val round = plan.roundInfo(competitionId = competitionId, roundId = assignment.roundId) ?: throw notFound()
        if (round.closed) throw closed()
        if (plan.judgeHasConflictOfInterest(
                competitionId = competitionId,
                roundId = assignment.roundId,
                entryId = checkNotNull(assignment.entry.id),
                judgeId = judgeId,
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
        publications.setEntryDisqualified(
            competitionId = competitionId,
            entryId = checkNotNull(assignment.entry.id),
            disqualified = true,
        )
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

    private fun requireJudge(
        user: User?,
        competitionId: UUID,
    ): User {
        if (user == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.findWithOrganization(competitionId) ?: throw notFound()
        return requireJudge(user, competition)
    }

    private fun requireJudge(
        user: User,
        competition: Competition,
    ): User {
        val organization = competition.organization
        if (!user.isMaster() && organization?.locked == true) throw notFound()
        if (!user.isMaster() &&
            user.organizations.none {
                it.organization.id == organization?.id && it.role == OrganizationRole.JUDGE
            }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return user
    }

    private fun User.toJudge(number: Int?) = JudgingJudge(id = checkNotNull(id), name = displayName, judgeNumber = number)

    private fun JudgingAssignment.review() =
        score?.let {
            JudgeReview(score = it, feedback = feedback, sheet = sheet, date = sheet?.date ?: reviewDate)
        }

    private fun JudgingAssignment.toOrganizerAssignment(
        round: JudgingRoundInfo?,
        ineligible: Boolean,
        judgeNumber: Int?,
    ) = OrganizerAssignment(
        id = checkNotNull(id),
        judge = judge.toJudge(number = judgeNumber),
        ineligible = ineligible,
        review = review(),
        round = round,
    )

    private fun BeerEntry.judgingProfileStyle(): BeerStyle? {
        if (beverageType != BeverageType.BEER) return null
        val baseField =
            catalogStyle.entryFields.firstOrNull { (val label, val type) ->
                type == StyleEntryFieldType.BASE_STYLE && label.trim().equals("Grunnleggende stil", ignoreCase = true)
            }
        return fieldValues.firstOrNull { it.fieldId == baseField?.id }?.baseStyle ?: catalogStyle
    }

    private fun JudgingAssignment.toJudgeAssignment(
        round: JudgingRoundInfo?,
        profileStyle: BeerStyle?,
        qualifications: List<JudgeQualification>,
        judgeNumber: Int?,
    ) = JudgeAssignment(
        id = checkNotNull(id),
        entryId = checkNotNull(entry.id),
        style = entry.style.toModel(),
        review = review(),
        round = round,
        beverageType = entry.beverageType,
        judgeName =
            if (entry.competition.showJudgeNames) {
                judge.displayName
            } else {
                backendText("backendPdfAnonymous", "number" to formatJudgeNumber(checkNotNull(judgeNumber)))
            },
        judgeQualifications = qualifications,
        styleProfile = profileStyle?.profile?.toData(),
        styleProfileSource = profileStyle?.let { "${styleCode(categoryNumber = it.category.number, code = it.code)} ${it.name}" },
        measurements =
            entry.measurements?.let { (val abv, val ibu, val ebc, val brewDate, val productionDate, val sweetness, val carbonation) ->
                EntryMeasurementsData(
                    abv = abv,
                    ibu = ibu,
                    ebc = ebc,
                    brewDate = brewDate,
                    productionDate = productionDate,
                    sweetness = sweetness,
                    carbonation = carbonation,
                )
            },
        customFields = entry.submittedFields(),
        disqualificationComment = entry.disqualificationComment,
    )

    private fun roundInfo(
        sites: List<JudgingSite>,
        rounds: List<JudgingRound>,
    ): Map<UUID, JudgingRoundInfo> {
        val sitesById = sites.associateBy { it.id }
        return rounds.associate { (val id, val siteId, val stage, val name, val closed) ->
            id to JudgingRoundInfo(id = id, name = name, siteName = sitesById.getValue(siteId).name, stage = stage, closed = closed)
        }
    }

    private fun roundInfo(rounds: List<JudgingPlanRepository.RoundWithSiteName>): Map<UUID, JudgingRoundInfo> =
        rounds.associate { (val round, val siteName) ->
            round.id to JudgingRoundInfo(
                id = round.id,
                name = round.name,
                siteName = siteName,
                stage = round.stage,
                closed = round.closed,
            )
        }

    private fun eligibility(
        competitionId: UUID,
        rounds: List<JudgingRound>,
    ) = JudgingEligibility(entries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds = rounds)

    private fun conflictOfInterest() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeConflict"))

    private fun panelManaged() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendPanelManaged"))

    private fun closed() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))

    private fun requireNotArchived(competition: Competition) =
        competitionService.requireCompetitionStatus(
            competition,
            CompetitionStatus.PLANNING,
            CompetitionStatus.REGISTRATION,
            CompetitionStatus.JUDGING,
        )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
