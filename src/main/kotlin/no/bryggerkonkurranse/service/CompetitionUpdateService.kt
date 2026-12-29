package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingSiteUsageRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class CompetitionUpdateService(
    private val competitionAccess: CompetitionAccessService,
    private val entries: BeerEntryRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val judgingSiteUsage: JudgingSiteUsageRepository,
    private val styleSelection: CompetitionStyleSelectionService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val editPolicy: CompetitionEditPolicy,
    private val persistence: CompetitionPersistenceService,
) {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(
        id: UUID,
        actorId: UUID,
        body: CompetitionWrite,
    ): CompetitionDetails {
        val competition = competitionAccess.manageableCompetition(id = id, actorId = actorId)
        val targetOrganization = competitionAccess.organization(actorId = actorId, requestedId = body.organizationId)
        DemoTenantBoundary.requireSameTenant(competition.organization?.id, targetOrganization.id)
        competition.organization = targetOrganization
        competition.openToAllBrewers = body.openToAllBrewers
        val requestedStatus = body.status
        if (!statusPolicy.canTransition(competition = competition, requested = requestedStatus)) throw invalidStatus()
        val rounds by lazy { roundDetailRepository.rounds(id, includePanelMembers = false) }
        val oldStages = competition.stages()
        val oldPreliminary = competition.advances(JudgingStage.PRELIMINARY)
        val oldCategoryFinal = competition.advances(JudgingStage.CATEGORY_FINAL)
        val stages = editPolicy.requestedStages(body = body) ?: oldStages
        val preliminary = body.preliminaryAdvances ?: oldPreliminary
        val categoryFinal = body.categoryFinalAdvances ?: oldCategoryFinal
        editPolicy.updateStagesIfNeeded(
            competition = competition,
            rounds = rounds,
            stages = stages,
            preliminary = preliminary,
            categoryFinal = categoryFinal,
            oldStages = oldStages,
            oldPreliminary = oldPreliminary,
            oldCategoryFinal = oldCategoryFinal,
        )
        val selected = styleSelection.selectedVersions(versionIds = body.styleVersionIds)
        val selectedIds = selected.map { it.id }.toSet()
        if (!selectedIds.containsAll(entries.findUsedVersionIds(id))) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByEntry"))
        }
        val restrictions = styleSelection.categoryRestrictions(selections = body.styleCategorySelections, versions = selected)
        editPolicy.validateEditableFields(
            competition = competition,
            body = body,
            selectedIds = selectedIds,
            restrictions = restrictions,
            stages = stages,
            preliminary = preliminary,
            categoryFinal = categoryFinal,
            oldStages = oldStages,
            oldPreliminary = oldPreliminary,
            oldCategoryFinal = oldCategoryFinal,
        )
        val restrictedVersions = restrictions.map { it.versionId }.toSet()
        if (restrictedVersions.isNotEmpty() &&
            entries.findUsedCategories(id).any {
                it.versionId in restrictedVersions && it !in restrictions
            }
        ) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCategoryUsedByEntry"))
        }
        val removedVersions = competition.styleVersions.mapNotNull { it.id }.filterNot { it in selectedIds }
        if (removedVersions.isNotEmpty()) {
            val sitesWithRounds = rounds.map { it.siteId }.toSet()
            if (judgingSiteUsage
                    .hasSiteForVersionsAndIds(competitionId = id, versionIds = removedVersions.toSet(), siteIds = sitesWithRounds)
            ) {
                throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByCompetition"))
            }
        }
        competition.name = body.name.trim()
        competition.eventDate = body.eventDate
        competition.registrationDeadline = body.registrationDeadline
        body.shareCategoryReviews?.let { competition.shareCategoryReviews = it }
        body.showJudgeNames?.let { competition.showJudgeNames = it }
        competition.status = requestedStatus
        competition.description = body.description?.trim()
        competition.styleCategories.retainAll(restrictions)
        val versions = selected.toSet()
        if (competition.styleVersions != versions) {
            // Flush removed category rows before deleting their parent selections.
            if (removedVersions.isNotEmpty()) persistence.persist(competition)
            competition.styleVersions.retainAll(versions)
            competition.styleVersions.addAll(versions)
            // Insert the parent selections before adding their categories.
            persistence.persist(competition)
        }
        competition.styleCategories.addAll(restrictions)
        return persistence.save(competition)
    }

    private fun invalidStatus() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionStatusTransition"))
}
