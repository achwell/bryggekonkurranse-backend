package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class JudgeAssignmentAccessService(
    private val users: UserRepository,
    private val competitions: CompetitionRepository,
    private val accessPolicy: JudgeCompetitionAccessPolicy,
) {
    fun requireJudge(
        competitionId: UUID,
        judgeId: UUID,
    ): User {
        val judge = users.findForJudgingAssignmentsById(judgeId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.findWithOrganization(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        accessPolicy.requireJudge(judge, competition)
        return judge
    }
}
