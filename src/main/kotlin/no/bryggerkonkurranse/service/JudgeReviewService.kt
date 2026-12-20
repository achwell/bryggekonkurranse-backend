package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import no.bryggerkonkurranse.mapper.JudgeAssignmentMapper

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.JudgeReviewWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgeConflictOfInterestRepository
import no.bryggerkonkurranse.repository.UserRepository

@Service
class JudgeReviewService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val competitions: CompetitionRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val conflictOfInterest: JudgeConflictOfInterestRepository,
    private val roundInfoRepository: JudgingRoundInfoRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
    private val assignmentMapper: JudgeAssignmentMapper,
) {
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
        statusPolicy.requireCompetitionStatus(competition, CompetitionStatus.JUDGING)
        val assignment =
            assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId)
                ?: throw notFound()
        if (assignment.entry.disqualificationComment != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntryDisqualified"))
        }
        val round = roundInfoRepository.roundInfo(competitionId = competitionId, roundId = assignment.roundId)
        if (round?.closed == true) throw closed()
        if (conflictOfInterest.judgeHasConflictOfInterest(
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
            if (sheet == null || body.score != null) throw JudgeSheetScoring.invalidSheet(backendText("backendCompleteBeerSheet"))
            if (sheet.qualification !in judge.effectiveJudgeQualifications()) {
                throw JudgeSheetScoring.invalidSheet(backendText("backendSelectProfileQualification"))
            }
            assignment.score = JudgeSheetScoring.criterionScore(criterion = sheet.aroma, maximum = 15, labelKey = "aroma") +
                JudgeSheetScoring.criterionScore(criterion = sheet.appearance, maximum = 5, labelKey = "appearance", requiresDeduction = false) +
                JudgeSheetScoring.criterionScore(criterion = sheet.flavor, maximum = 25, labelKey = "flavor") +
                JudgeSheetScoring.criterionScore(criterion = sheet.mouthfeel, maximum = 5, labelKey = "mouthfeel", requiresDeduction = false)
            assignment.sheet = CompletedJudgeSheet(assessment = sheet, date = date)
        } else {
            if (sheet != null) throw JudgeSheetScoring.invalidSheet(backendText("backendSheetOnlyForBeer"))
            assignment.score = body.score?.let(JudgeSheetScoring::wholeScore) ?: throw JudgeSheetScoring.invalidSheet(backendText("backendEnterScore"))
            assignment.reviewDate = date
        }
        assignment.feedback = body.feedback?.trim()?.takeIf { it.isNotEmpty() }
        val profile = assignmentMapper.judgingProfileStyle(assignment.entry)
        return assignmentMapper.run { assignment.toJudgeAssignment(
            round,
            profile,
            judge.effectiveJudgeQualifications(),
            judgeNumbers.judgeNumber(competitionId = competitionId, judgeId = judgeId),
        ) }
    }

    private fun requireJudge(user: User, competition: Competition) {
        val organization = competition.organization
        if (!user.isMaster() && organization?.locked == true) notFound()
        if (!user.isMaster() && user.organizations.none { it.organization.id == organization?.id && it.role == OrganizationRole.JUDGE }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
    }
    private fun closed() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))
    private fun conflictOfInterest() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeConflict"))
    private fun notFound(): Nothing = throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
