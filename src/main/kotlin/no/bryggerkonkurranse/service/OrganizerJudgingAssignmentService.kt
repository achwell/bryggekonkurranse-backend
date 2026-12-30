package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.model.AssignJudge
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingRoundInfo
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.OrganizerAssignment
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import no.bryggerkonkurranse.repository.JudgingSiteRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class OrganizerJudgingAssignmentService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val roundInfoRepository: JudgingRoundInfoRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val siteRepository: JudgingSiteRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun assign(
        competitionId: UUID,
        actorId: UUID,
        body: AssignJudge,
    ): OrganizerAssignment {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId)
        statusPolicy
            .requireCompetitionStatus(competition, CompetitionStatus.PLANNING, CompetitionStatus.REGISTRATION, CompetitionStatus.JUDGING)
        val rounds = roundDetailRepository.rounds(competitionId, includePanelMembers = false)
        (val id, val siteId, val stage, val name1 = name, val closed, val entryIds, val panelManaged) =
            rounds.firstOrNull { it.id == body.roundId }
                ?: notFound()
        if (closed) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))
        if (panelManaged) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendPanelManaged"))
        (val name, val judgeIds) = siteRepository.site(competitionId = competitionId, siteId = siteId) ?: notFound()
        if (body.entryId !in entryIds || body.judgeId !in judgeIds) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendAssignmentNeedsRoundSite"))
        }
        val judge = users.findWithRolesAndOrganizationsById(body.judgeId)
        if (judge == null ||
            (
                !judge.isMaster() &&
                    judge.organizations.none { it.organization.id == competition.organization?.id && it.role == OrganizationRole.JUDGE }
            ) ||
            !judge.judgeActive
        ) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendSelectJudgeRole"))
        }
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val entry = allEntries.firstOrNull { it.id == body.entryId } ?: notFound()
        val eligibility = JudgingEligibility(entries = allEntries, rounds = rounds)
        if (eligibility.ineligibleForAssignment(body.entryId, id, body.judgeId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeConflict"))
        }
        if (assignments.existsByRoundIdAndEntryIdAndJudgeId(id, body.entryId, body.judgeId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeAlreadyAssigned"))
        }
        val number = judgeNumbers.registerJudgeNumbers(competitionId, listOf(body.judgeId))[body.judgeId]
        val saved = assignments.saveAndFlush(JudgingAssignment(entry = entry, judge = judge, roundId = id))
        return OrganizerAssignment(
            id = checkNotNull(saved.id),
            judge = no.bryggerkonkurranse.model.JudgingJudge(checkNotNull(judge.id), judge.displayName, number),
            ineligible = false,
            review =
                saved.score?.let {
                    no.bryggerkonkurranse.model.JudgeReview(it, saved.feedback, saved.sheet, saved.sheet?.date ?: saved.reviewDate)
                },
            round = JudgingRoundInfo(id, name1, name, stage, closed),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun remove(
        competitionId: UUID,
        actorId: UUID,
        assignmentId: UUID,
    ) {
        val competition = competitionAccess.manageableCompetition(id = competitionId, actorId = actorId)
        statusPolicy
            .requireCompetitionStatus(competition, CompetitionStatus.PLANNING, CompetitionStatus.REGISTRATION, CompetitionStatus.JUDGING)
        val assignment = assignments.findByIdAndEntryCompetitionId(assignmentId, competitionId) ?: notFound()
        val round = roundInfoRepository.roundPolicy(competitionId, assignment.roundId)
        if (round?.closed == true) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRoundClosed"))
        if (round?.panelManaged == true) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendPanelManaged"))
        assignments.delete(assignment)
    }

    private fun notFound(): Nothing = throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
