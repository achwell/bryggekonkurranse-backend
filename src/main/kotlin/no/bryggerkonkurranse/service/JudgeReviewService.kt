package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.mapper.JudgeAssignmentMapper
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.JudgeReviewWrite
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgeConflictOfInterestRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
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
    private val scoring: JudgeReviewScoringService,
    private val accessPolicy: JudgeCompetitionAccessPolicy,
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
        accessPolicy.requireJudge(user = judge, competition = competition)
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
        val qualifications = scoring.apply(assignment = assignment, judge = judge, body = body, date = date)
        val profile = assignmentMapper.judgingProfileStyle(assignment.entry)
        return assignmentMapper.run {
            assignment.toJudgeAssignment(
                round,
                profile,
                qualifications,
                judgeNumbers.judgeNumber(competitionId = competitionId, judgeId = judgeId),
            )
        }
    }

    private fun closed() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))

    private fun conflictOfInterest() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeConflict"))

    private fun notFound(): Nothing = throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
