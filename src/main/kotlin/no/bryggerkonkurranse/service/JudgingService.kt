package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.RecordedEntryField
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.AssignJudge
import no.bryggerkonkurranse.model.BeverageType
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
import no.bryggerkonkurranse.repository.EntryStyleRepository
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
    private val styles: EntryStyleRepository,
    private val assignments: JudgingAssignmentRepository,
    private val publications: CompetitionResultRepository,
    private val users: UserRepository,
    private val plan: JudgingPlanRepository,
) {
    fun workspace(competitionId: UUID, actorId: UUID): JudgingWorkspace {
        val competition = competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val sites = plan.sites(competitionId)
        val rounds = plan.rounds(competitionId)
        val information = roundInfo(sites, rounds)
        val entriesInCompetition = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val eligibility = JudgingEligibility(entriesInCompetition, rounds)
        val judges = users.findAllWithRole(Role.JUDGE).map { it.toJudge() }
        val grouped = assignments.findAllByEntryCompetitionId(competitionId).groupBy { it.entry.id }
        val beers = entriesInCompetition.map { entry ->
            val entryId = checkNotNull(entry.id)
            JudgingEntry(
                entryId, entry.name, entry.style.toModel(),
                grouped[entryId].orEmpty().map { assignment ->
                    val ineligible = eligibility.ineligibleForAssignment(entryId, assignment.roundId, checkNotNull(assignment.judge.id))
                    assignment.toOrganizerAssignment(information[assignment.roundId], ineligible)
                }.sortedBy { it.judge.name },
                judges.map { it.id }.filter { it in eligibility.ineligibleForCategory(entry.style.category()) },
                entry.disqualificationComment,
            )
        }
        val roundsWithEligibility = rounds.map { round ->
            val ineligible = eligibility.ineligibleForOverallRound(round.id)
            round.copy(ineligibleJudgeIds = judges.map { it.id }.filter { it in ineligible })
        }
        val activeCategories = entriesInCompetition.map { it.style.category() }.toSet()
        val (activeSites, inactiveSites) = sites.partition { JudgingCategory(it.versionId, it.categoryNumber) in activeCategories }
        val roundSiteIds = rounds.map { it.siteId }.toSet()
        return JudgingWorkspace(judges, beers, activeSites, roundsWithEligibility, inactiveSites.filter { it.id in roundSiteIds },
            !competition.judgingStarted)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun assign(competitionId: UUID, actorId: UUID, body: AssignJudge): OrganizerAssignment {
        competitionService.manageableCompetition(competitionId, actorId)
        val entry = entries.findByIdAndCompetitionId(body.entryId, competitionId) ?: throw notFound()
        val rounds = plan.rounds(competitionId)
        val round = rounds.firstOrNull { it.id == body.roundId } ?: throw notFound()
        val site = plan.sites(competitionId).first { it.id == round.siteId }
        if (round.closed) throw closed()
        if (body.entryId !in round.entryIds || body.judgeId !in site.judgeIds) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendAssignmentNeedsRoundSite"))
        }
        val judge = users.findById(body.judgeId).orElse(null)
        if (judge == null || Role.JUDGE !in judge.roles) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendSelectJudgeRole"))
        }
        val eligibility = eligibility(competitionId, rounds)
        if (eligibility.ineligibleForAssignment(body.entryId, round.id, body.judgeId)) throw conflictOfInterest()
        if (assignments.existsByRoundIdAndEntryIdAndJudgeId(round.id, body.entryId, body.judgeId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeAlreadyAssigned"))
        }
        return assignments.saveAndFlush(JudgingAssignment(entry, judge, round.id))
            .toOrganizerAssignment(JudgingRoundInfo(round.id, round.name, site.name, round.stage, round.closed), false)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun remove(competitionId: UUID, actorId: UUID, assignmentId: UUID) {
        competitionService.manageableCompetition(competitionId, actorId)
        val assignment = assignments.findByIdAndEntryCompetitionId(assignmentId, competitionId) ?: throw notFound()
        if (roundInfo(competitionId)[assignment.roundId]?.closed == true) throw closed()
        assignments.delete(assignment)
    }

    fun assignedBeers(competitionId: UUID, judgeId: UUID): List<JudgeAssignment> {
        val judge = requireJudge(users.findById(judgeId).orElse(null))
        val qualifications = judge.effectiveJudgeQualifications()
        if (!competitions.existsById(competitionId)) throw notFound()
        val rounds = plan.rounds(competitionId)
        val information = roundInfo(plan.sites(competitionId), rounds)
        val eligibility = eligibility(competitionId, rounds)
        val assigned = assignments.findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, judgeId)
            .filterNot {
                it.entry.disqualificationComment != null ||
                    eligibility.ineligibleForAssignment(checkNotNull(it.entry.id), it.roundId, judgeId)
            }
        val profileSources = assigned.map { it.entry.judgingProfileSource() }
        val profiles = profileSources.filterNotNull().distinct().associateWith(::resolveProfileStyle)
        return assigned.zip(profileSources) { assignment, source ->
            assignment.toJudgeAssignment(information[assignment.roundId], profiles[source], qualifications)
        }
            .sortedBy { it.round?.stage }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun review(competitionId: UUID, judgeId: UUID, assignmentId: UUID, body: JudgeReviewWrite): JudgeAssignment {
        val judge = requireJudge(users.lockById(judgeId))
        competitions.lockById(competitionId) ?: throw notFound()
        val assignment = assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId)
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
            assignment.score = body.score?.intValueExact() ?: throw invalidSheet(backendText("backendEnterScore"))
            assignment.reviewDate = date
        }
        assignment.feedback = body.feedback?.trim()?.takeIf { it.isNotEmpty() }
        val profile = assignment.entry.judgingProfileSource()?.let(::resolveProfileStyle)
        return assignment.toJudgeAssignment(round, profile, judge.effectiveJudgeQualifications())
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun disqualify(competitionId: UUID, judgeId: UUID, assignmentId: UUID, body: DisqualificationWrite) {
        requireJudge(users.lockById(judgeId))
        competitions.lockById(competitionId) ?: throw notFound()
        val assignment = assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId)
            ?: throw notFound()
        val rounds = plan.rounds(competitionId)
        val round = rounds.firstOrNull { it.id == assignment.roundId } ?: throw notFound()
        if (round.closed) throw closed()
        if (eligibility(competitionId, rounds).ineligibleForAssignment(
                checkNotNull(assignment.entry.id), assignment.roundId, judgeId,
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
        publications.findByCompetitionId(competitionId)?.rows
            ?.firstOrNull { it.entryId == assignment.entry.id }?.disqualified = true
    }

    private fun criterionScore(
        criterion: JudgeCriterion,
        maximum: Int,
        labelKey: String,
        requiresDeduction: Boolean = true,
    ): Int {
        val label = backendText(labelKey).lowercase(java.util.Locale.ROOT)
        val score = criterion.score?.intValueExact()
            ?: throw invalidSheet(backendText("backendCriterionScoreRequired", "criterion" to label))
        if (score !in 0..maximum) throw invalidSheet(
            backendText("backendCriterionScoreRange", "maximum" to maximum.toString(), "criterion" to label),
        )
        if (requiresDeduction && score < maximum && criterion.deduction.isNullOrBlank()) {
            throw invalidSheet(backendText("backendCriterionDeduction", "criterion" to label))
        }
        return score
    }

    private fun invalidSheet(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)

    private fun requireJudge(user: User?): User {
        if (user == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (Role.JUDGE !in user.roles) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        return user
    }

    private fun User.toJudge() = JudgingJudge(checkNotNull(id), displayName)

    private fun JudgingAssignment.review() = score?.let { JudgeReview(it, feedback, sheet, sheet?.date ?: reviewDate) }

    private fun JudgingAssignment.toOrganizerAssignment(round: JudgingRoundInfo?, ineligible: Boolean) =
        OrganizerAssignment(checkNotNull(id), judge.toJudge(), ineligible, review(), round)

    private data class ProfileSource(val style: RegisteredBeerStyle, val baseStyle: RecordedEntryField? = null)

    private fun BeerEntry.judgingProfileSource(): ProfileSource? {
        if (beverageType != BeverageType.BEER) return null
        val baseStyle = fieldValues.firstOrNull {
            !it.value.isNullOrBlank() && it.field.type == StyleEntryFieldType.BASE_STYLE &&
                    it.field.label.trim().equals("Grunnleggende stil", ignoreCase = true)
        }
        return ProfileSource(style, baseStyle)
    }

    private fun resolveProfileStyle(source: ProfileSource): BeerStyle? {
        val (style, baseStyle) = source
        if (baseStyle != null) {
            val id = baseStyle.value?.let { runCatching { UUID.fromString(it) }.getOrNull() }
            val selected = id?.let(styles::findStyleById)
            if (selected != null) return selected

            // Editing a style version can regenerate its style IDs, while the entry retains its original label.
            val label = baseStyle.displayValue ?: return null
            val current = styles.baseStyles(style.versionId).singleOrNull { it.displayLabel() == label }
            return current?.let { styles.findStyleById(it.id) }
        }
        return styles.findByStyleReference(style.versionId, style.categoryNumber, style.code)
    }

    private fun JudgingAssignment.toJudgeAssignment(
        round: JudgingRoundInfo?,
        profileStyle: BeerStyle?,
        qualifications: List<JudgeQualification>,
    ) =
        JudgeAssignment(
            checkNotNull(id), checkNotNull(entry.id), entry.style.toModel(), review(), round,
            entry.beverageType, judge.displayName, qualifications, profileStyle?.profile?.toData(),
            profileStyle?.let { "${styleCode(it.category.number, it.code)} ${it.name}" },
            entry.measurements?.let {
                EntryMeasurementsData(it.abv, it.ibu, it.ebc, it.brewDate, it.productionDate, it.sweetness, it.carbonation)
            },
            entry.submittedFields(),
            entry.disqualificationComment,
        )

    private fun roundInfo(competitionId: UUID): Map<UUID, JudgingRoundInfo> =
        roundInfo(plan.sites(competitionId), plan.rounds(competitionId))

    private fun roundInfo(sites: List<JudgingSite>, rounds: List<JudgingRound>): Map<UUID, JudgingRoundInfo> {
        val sitesById = sites.associateBy { it.id }
        return rounds.associate { round ->
            round.id to JudgingRoundInfo(round.id, round.name, sitesById.getValue(round.siteId).name, round.stage, round.closed)
        }
    }

    private fun eligibility(competitionId: UUID, rounds: List<JudgingRound>) =
        JudgingEligibility(entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds)

    private fun conflictOfInterest() =
        ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeConflict"))

    private fun closed() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
