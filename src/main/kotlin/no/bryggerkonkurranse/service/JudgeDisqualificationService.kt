package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgeConflictOfInterestRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class JudgeDisqualificationService(
    private val competitions: CompetitionRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val conflictOfInterest: JudgeConflictOfInterestRepository,
    private val roundInfoRepository: JudgingRoundInfoRepository,
    private val publications: CompetitionResultRepository,
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val accessPolicy: JudgeCompetitionAccessPolicy,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun disqualify(
        competitionId: UUID,
        judgeId: UUID,
        assignmentId: UUID,
        body: DisqualificationWrite,
    ) {
        val judge = users.lockWithRolesAndOrganizationsById(judgeId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.lockByIdWithOrganization(competitionId) ?: notFound()
        accessPolicy.requireJudge(judge, competition)
        statusPolicy.requireCompetitionStatus(competition, CompetitionStatus.JUDGING)
        val assignment = assignments.findByIdAndEntryCompetitionIdAndJudgeId(assignmentId, competitionId, judgeId) ?: notFound()
        val round = roundInfoRepository.roundInfo(competitionId = competitionId, roundId = assignment.roundId) ?: notFound()
        if (round.closed) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))
        if (conflictOfInterest.judgeHasConflictOfInterest(competitionId, assignment.roundId, checkNotNull(assignment.entry.id), judgeId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeConflict"))
        }
        if (assignment.entry.disqualificationComment != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntryAlreadyDisqualified"))
        }
        val comment = body.comment.trim()
        if (comment.isEmpty()) throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendDisqualificationReasonRequired"))
        assignment.entry.disqualificationComment = comment
        publications.setEntryDisqualified(competitionId, checkNotNull(assignment.entry.id), true)
    }

    private fun notFound(): Nothing = throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
