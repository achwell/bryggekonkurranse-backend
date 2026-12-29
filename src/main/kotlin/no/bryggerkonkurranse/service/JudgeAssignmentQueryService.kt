package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.JudgeAssignmentMapper
import no.bryggerkonkurranse.model.JudgeAssignment
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentEligibilityRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class JudgeAssignmentQueryService(
    private val assignmentAccess: JudgeAssignmentAccessService,
    private val assignments: JudgingAssignmentRepository,
    private val assignmentEligibility: JudgingAssignmentEligibilityRepository,
    private val entries: BeerEntryRepository,
    private val roundInfoRepository: JudgingRoundInfoRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val judgeNumbers: CompetitionJudgeNumberRepository,
    private val mapper: JudgeAssignmentMapper,
) {
    fun assignedBeers(
        competitionId: UUID,
        judgeId: UUID,
    ): List<JudgeAssignment> = assignedBeersPage(competitionId, judgeId, ListPageQuery(size = 100)).items

    fun assignedBeersPage(
        competitionId: UUID,
        judgeId: UUID,
        query: ListPageQuery,
    ): PagedList<JudgeAssignment> {
        val judge = assignmentAccess.requireJudge(competitionId, judgeId)
        val page =
            assignmentEligibility.findEligibleAssignmentIds(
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
            items =
                assignmentIds.mapNotNull(byId::get).map { assignment ->
                    mapper.run {
                        assignment.toJudgeAssignment(
                            information[assignment.roundId],
                            mapper.judgingProfileStyle(assignment.entry),
                            qualifications,
                            judgeNumber,
                        )
                    }
                },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }
}
