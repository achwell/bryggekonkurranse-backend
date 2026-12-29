package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionListingService(
    private val pages: CompetitionPageListingService,
    private val entries: BeerEntryRepository,
    private val users: UserRepository,
    private val judgingProgress: JudgingProgressRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val access: CompetitionAccessService,
    private val assignments: JudgingAssignmentRepository,
) {
    fun get(
        id: UUID,
        actorId: UUID,
    ): CompetitionDetails {
        val competition = access.visibleCompetition(id, actorId).competition
        return competition.toDetails(
            guidelineSettings.defaultGuidelineId(),
            entries.existsByCompetitionId(id),
            judgingProgress.hasJudgingBeenDone(id),
            judgingProgress.readyForJudging(id),
        )
    }

    private fun user(id: UUID) = users.findById(id).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }

    fun judgeAssignmentCompetitionIds(actorId: UUID): Set<UUID> {
        user(actorId)
        return assignments.findAssignedCompetitionIds(actorId)
    }

    fun list(
        actorId: UUID,
        organizationId: UUID?,
    ): List<CompetitionDetails> = pages.listPage(actorId, organizationId, ListPageQuery(size = 100), archived = null).items
}
