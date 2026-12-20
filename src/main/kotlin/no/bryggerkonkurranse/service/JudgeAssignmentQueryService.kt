package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import no.bryggerkonkurranse.mapper.JudgeAssignmentMapper
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.JudgingRoundInfo
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class JudgeAssignmentQueryService(
    private val users: UserRepository,
    private val competitions: CompetitionRepository,
    private val assignments: JudgingAssignmentRepository,
    private val entries: BeerEntryRepository,
    private val roundInfoRepository: JudgingRoundInfoRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
    private val mapper: JudgeAssignmentMapper,
) {
    fun assignedBeers(competitionId: UUID, judgeId: UUID): List<JudgeAssignment> {
        val judge = users.findForJudgingAssignmentsById(judgeId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.findWithOrganization(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!judge.isMaster() && competition.organization?.locked == true) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!judge.isMaster() && judge.organizations.none { it.organization.id == competition.organization?.id && it.role == OrganizationRole.JUDGE }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val roundDetails = roundDetailRepository.roundsWithSiteNames(competitionId)
        val rounds = roundDetails.map { it.round }
        val information = roundDetails.associate { (val round, val siteName) -> round.id to JudgingRoundInfo(round.id, round.name, siteName, round.stage, round.closed) }
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val eligibility = JudgingEligibility(entries = allEntries, rounds = rounds)
        val assigned = assignments.findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, judgeId).filterNot { assignment ->
            assignment.entry.disqualificationComment != null || eligibility.ineligibleForAssignment(
                entryId = checkNotNull(assignment.entry.id), roundId = assignment.roundId, judgeId = judgeId,
            )
        }
        val number = judgeNumbers.judgeNumber(competitionId, judgeId)
        val qualifications = judge.effectiveJudgeQualifications()
        return assigned.map { assignment -> mapper.run { assignment.toJudgeAssignment(
            information[assignment.roundId], mapper.judgingProfileStyle(assignment.entry), qualifications, number,
        ) } }
    }

    fun assignedBeersPage(
        competitionId: UUID,
        judgeId: UUID,
        query: ListPageQuery,
    ): PagedList<JudgeAssignment> {
        val judge = users.findForJudgingAssignmentsById(judgeId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.findWithOrganization(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!judge.isMaster() && competition.organization?.locked == true) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (!judge.isMaster() && judge.organizations.none { it.organization.id == competition.organization?.id && it.role == OrganizationRole.JUDGE }) throw ResponseStatusException(HttpStatus.FORBIDDEN)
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
        val information = roundInfoRepository.roundInfos(competitionId, byId.values.map { it.roundId }.toSet())
        val judgeNumber = judgeNumbers.judgeNumber(competitionId = competitionId, judgeId = judgeId)
        val qualifications = judge.effectiveJudgeQualifications()
        return PagedList(
            items = assignmentIds.mapNotNull(byId::get).map { assignment ->
                mapper.run { assignment.toJudgeAssignment(
                    information[assignment.roundId],
                    mapper.judgingProfileStyle(assignment.entry),
                    qualifications,
                    judgeNumber,
                ) }
            },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }

}
