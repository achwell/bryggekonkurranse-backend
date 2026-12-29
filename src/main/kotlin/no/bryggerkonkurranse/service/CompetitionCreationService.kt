package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionStyleCategory
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.JudgingPlanCopyRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class CompetitionCreationService(
    private val users: UserRepository,
    private val access: CompetitionAccessService,
    private val styleSelection: CompetitionStyleSelectionService,
    private val editPolicy: CompetitionEditPolicy,
    private val judgingPlanCopy: JudgingPlanCopyRepository,
    private val persistence: CompetitionPersistenceService,
) {
    @Transactional
    fun create(
        actorId: UUID,
        body: CompetitionWrite,
    ): CompetitionDetails {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        val source = body.copyFromCompetitionId?.let { sourceId -> access.manageableCompetition(id = sourceId, actorId = actorId) }
        val initialStatus = body.status
        if (initialStatus != CompetitionStatus.PLANNING && initialStatus != CompetitionStatus.REGISTRATION) {
            throw invalidStatus()
        }
        val organization = access.organization(actorId = actorId, requestedId = body.organizationId)
        source?.let { DemoTenantBoundary.requireSameTenant(it.organization?.id, organization.id) }
        val competition =
            Competition(
                organizer = actor,
                name = body.name.trim(),
                eventDate = body.eventDate,
                description = body.description?.trim(),
                registrationDeadline = body.registrationDeadline,
                shareCategoryReviews = body.shareCategoryReviews ?: source?.shareCategoryReviews ?: false,
                showJudgeNames = body.showJudgeNames ?: source?.showJudgeNames ?: false,
                status = initialStatus,
                organization = organization,
                openToAllBrewers = body.openToAllBrewers,
            )
        competition.configureStages(
            stages = source?.stages() ?: (editPolicy.requestedStages(body = body) ?: JudgingStage.entries),
            preliminaryAdvances = source?.advances(JudgingStage.PRELIMINARY) ?: body.preliminaryAdvances ?: 1,
            categoryFinalAdvances = source?.advances(JudgingStage.CATEGORY_FINAL) ?: body.categoryFinalAdvances ?: 1,
        )
        val selected =
            source?.styleVersions?.toList()
                ?: body.styleVersionIds.takeIf { it.isNotEmpty() }?.let(styleSelection::selectedVersions)
                ?: listOfNotNull(styleSelection.defaultVersion())
        competition.styleVersions.addAll(selected)
        val restrictions =
            source
                ?.styleCategories
                ?.filter { category ->
                    selected.any { it.id == category.versionId }
                }?.map { (val versionId, val categoryNumber) ->
                    CompetitionStyleCategory(
                        versionId = versionId,
                        categoryNumber = categoryNumber,
                    )
                }
                ?: styleSelection.categoryRestrictions(selections = body.styleCategorySelections, versions = selected)
        if (restrictions.isNotEmpty()) persistence.persist(competition)
        competition.styleCategories.addAll(restrictions)
        val created = persistence.save(competition)
        source?.id?.let { sourceId -> judgingPlanCopy.copySetup(sourceCompetitionId = sourceId, targetCompetitionId = created.id) }
        return created
    }

    private fun invalidStatus() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionStatusTransition"))
}
