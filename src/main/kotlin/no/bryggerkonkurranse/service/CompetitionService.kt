package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionStyleCategory
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionCategorySelection
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionOrganizer
import no.bryggerkonkurranse.model.CompetitionOrganizers
import no.bryggerkonkurranse.model.CompetitionOrganizersWrite
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompetitionStyleVersion
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.UserRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionService(
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
    private val users: UserRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val versions: StyleGuidelineVersionRepository,
    private val organizations: OrganizationRepository,
) {
    fun list(actorId: UUID, organizationId: UUID?): List<CompetitionDetails> {
        val actor = user(actorId)
        if (organizationId != null && !actor.isMaster() && actor.organizations.none { it.organization.id == organizationId }) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        val defaultId = guidelineSettings.defaultGuidelineId()
        val allCompetitions =
            competitions.findAllByOrderByNameAsc().filter {
                it.organization?.locked != true && (actor.isMaster() || it.openToAllBrewers || (organizationId != null && it.organization?.id == organizationId))
            }
        if (allCompetitions.isEmpty()) return emptyList()
        val competitionIds = allCompetitions.mapNotNull { it.id }.toSet()
        val competitionIdsWithEntries = entries.findCompetitionIdsWithEntries(competitionIds)
        val competitionIdsWithJudgingDone = judgingPlan.competitionsWithJudgingDone(competitionIds)
        return allCompetitions.map { competition ->
            val competitionId = checkNotNull(competition.id)
            competition.toDetails(
                defaultId,
                competitionId in competitionIdsWithEntries,
                competitionId in competitionIdsWithJudgingDone,
            )
        }
    }

    fun get(
        id: UUID,
        actorId: UUID,
    ): CompetitionDetails {
        val competition = visibleCompetition(id, actorId)
        return competition.toDetails(
            guidelineSettings.defaultGuidelineId(),
            entries.existsByCompetitionId(id),
            judgingPlan.hasJudgingBeenDone(id),
        )
    }

    internal fun visibleCompetition(
        id: UUID,
        actorId: UUID,
    ): Competition {
        user(actorId)
        val competition = competitions.findDetailsById(id) ?: throw notFound()
        if (competition.organization?.locked == true) throw notFound()
        val actor = user(actorId)
        if (!actor.isMaster() && !competition.openToAllBrewers && actor.organizations.none { it.organization.id == competition.organization?.id }) throw notFound()
        return competition
    }

    private fun user(id: UUID): User = users.findById(id).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }

    private fun organization(actorId: UUID, requestedId: UUID?): no.bryggerkonkurranse.entity.Organization? {
        val actor = user(actorId)
        if (actor.isMaster()) {
            return (requestedId?.let { organizations.findById(it).orElse(null)?.takeUnless { org -> org.locked } } ?: organizations.findAll().filterNot { it.locked }.minByOrNull { it.name })
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        val membership = actor.organizations.firstOrNull { requestedId == null || it.organization.id == requestedId }
        if (membership == null || membership.organization.locked || membership.role !in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER)) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        return membership.organization
    }

    @Transactional
    fun create(
        actorId: UUID,
        body: CompetitionWrite,
    ): CompetitionDetails {
        val actor = user(actorId)
        val source = body.copyFromCompetitionId?.let { manageableCompetition(it, actorId) }
        val initialStatus = body.status
        if (initialStatus != CompetitionStatus.PLANNING && initialStatus != CompetitionStatus.REGISTRATION) {
            throw invalidStatus()
        }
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
                organization = organization(actorId, body.organizationId),
                openToAllBrewers = body.openToAllBrewers,
            )
        competition.configureStages(
            if (source != null) source.stages() else requestedStages(body) ?: JudgingStage.entries,
            source?.advances(JudgingStage.PRELIMINARY) ?: body.preliminaryAdvances ?: 1,
            source?.advances(JudgingStage.CATEGORY_FINAL) ?: body.categoryFinalAdvances ?: 1,
        )
        val selected =
            source?.styleVersions?.toList()
                ?: body.styleVersionIds.takeIf { it.isNotEmpty() }?.let(::selectedVersions)
                ?: listOfNotNull(defaultVersion())
        competition.styleVersions.addAll(selected)
        val restrictions =
            if (source != null) {
                source.styleCategories
                    .filter { category -> selected.any { it.id == category.versionId } }
                    .map { CompetitionStyleCategory(it.versionId, it.categoryNumber) }
            } else {
                categoryRestrictions(body.styleCategorySelections.orEmpty(), selected)
            }
        if (restrictions.isNotEmpty()) persist(competition)
        competition.styleCategories.addAll(restrictions)
        val created = save(competition)
        source?.id?.let { judgingPlan.copySetup(it, created.id) }
        return created
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(
        id: UUID,
        actorId: UUID,
        body: CompetitionWrite,
    ): CompetitionDetails {
        val competition = manageableCompetition(id, actorId)
        competition.organization = organization(actorId, body.organizationId)
        competition.openToAllBrewers = body.openToAllBrewers
        val requestedStatus = body.status
        if (!canTransition(competition, requestedStatus)) throw invalidStatus()
        val rounds by lazy { judgingPlan.rounds(id) }
        val oldStages = competition.stages()
        val oldPreliminary = competition.advances(JudgingStage.PRELIMINARY)
        val oldCategoryFinal = competition.advances(JudgingStage.CATEGORY_FINAL)
        val stages = requestedStages(body) ?: oldStages
        val preliminary = body.preliminaryAdvances ?: oldPreliminary
        val categoryFinal = body.categoryFinalAdvances ?: oldCategoryFinal
        if (stages != oldStages || preliminary != oldPreliminary || categoryFinal != oldCategoryFinal) {
            if (rounds.isNotEmpty()) {
                throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStagesLocked"))
            }
            competition.configureStages(stages, preliminary, categoryFinal)
        }
        val selected = selectedVersions(body.styleVersionIds)
        val selectedIds = selected.map { it.id }.toSet()
        if (!selectedIds.containsAll(entries.findUsedVersionIds(id))) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByEntry"))
        }
        val restrictions = categoryRestrictions(body.styleCategorySelections, selected)
        when (competition.status) {
            CompetitionStatus.PLANNING -> {
                Unit
            }

            CompetitionStatus.REGISTRATION -> {
                val currentVersionIds = competition.styleVersions.mapNotNull { it.id }.toSet()
                if (body.name != competition.name || body.eventDate != competition.eventDate ||
                    body.description != competition.description || body.registrationDeadline != competition.registrationDeadline ||
                    selectedIds != currentVersionIds || restrictions.toSet() != competition.styleCategories
                ) {
                    throw readOnly()
                }
            }

            CompetitionStatus.JUDGING, CompetitionStatus.COMPLETED, CompetitionStatus.ARCHIVED -> {
                val unchanged =
                    body.name == competition.name && body.eventDate == competition.eventDate &&
                        body.description == competition.description && body.registrationDeadline == competition.registrationDeadline &&
                        selectedIds == competition.styleVersions.mapNotNull { it.id }.toSet() &&
                        restrictions.toSet() == competition.styleCategories && stages == oldStages &&
                        preliminary == oldPreliminary && categoryFinal == oldCategoryFinal &&
                        (body.shareCategoryReviews == null || body.shareCategoryReviews == competition.shareCategoryReviews) &&
                        (body.showJudgeNames == null || body.showJudgeNames == competition.showJudgeNames)
                if (!unchanged) throw readOnly()
            }
        }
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
            if (judgingPlan.sites(id).any { it.versionId in removedVersions && it.id in sitesWithRounds }) {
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
            if (removedVersions.isNotEmpty()) persist(competition)
            competition.styleVersions.retainAll(versions)
            competition.styleVersions.addAll(versions)
            // Insert the parent selections before adding their categories.
            persist(competition)
        }
        competition.styleCategories.addAll(restrictions)
        return save(competition)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun delete(
        id: UUID,
        actorId: UUID,
    ) {
        val competition = manageableCompetition(id, actorId)
        if (competition.status != CompetitionStatus.PLANNING) throw readOnly()
        if (entries.existsByCompetitionId(id)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionHasEntries"))
        }
        competitions.delete(competition)
    }

    fun organizers(
        id: UUID,
        actorId: UUID,
    ): CompetitionOrganizers {
        val competition = organizerManagementCompetition(id, actorId, lock = false)
        val candidates =
            (users.findAllWithOrganizationRole(OrganizationRole.ORGANIZER, checkNotNull(competition.organization?.id)) + competition.coOrganizers)
                .distinctBy { it.id }
                .filter { it.id != competition.organizer?.id }
                .sortedWith(compareBy({ it.displayName }, { it.id }))
        return CompetitionOrganizers(
            candidates.map { CompetitionOrganizer(checkNotNull(it.id), it.displayName, it.organizations.any { m -> m.organization.id == competition.organization?.id && m.role == OrganizationRole.ORGANIZER }) },
            competition.coOrganizers.map { checkNotNull(it.id) }.sorted(),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun updateOrganizers(
        id: UUID,
        actorId: UUID,
        body: CompetitionOrganizersWrite,
    ) {
        val competition = organizerManagementCompetition(id, actorId)
        if (competition.status != CompetitionStatus.PLANNING) throw readOnly()
        val ids = body.organizerIds.toSet()
        if (ids.size != body.organizerIds.size || competition.organizer?.id in ids) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidOrganizers"))
        }
        val selected = users.findAllById(ids)
        val existing = competition.coOrganizers.map { it.id }.toSet()
        if (selected.size != ids.size || selected.any { it.organizations.none { m -> m.organization.id == competition.organization?.id && m.role == OrganizationRole.ORGANIZER } && it.id !in existing }) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendSelectOrganizers"))
        }
        competition.coOrganizers.retainAll(selected.toSet())
        competition.coOrganizers.addAll(selected)
        competitions.saveAndFlush(competition)
    }

    private fun organizerManagementCompetition(
        id: UUID,
        actorId: UUID,
        lock: Boolean = true,
    ): Competition {
        val competition = manageableCompetition(id, actorId, lock)
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (!actor.isMaster() && actor.organizations.none { it.organization.id == competition.organization?.id && it.role in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER) }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return competition
    }

    internal fun manageableCompetition(
        id: UUID,
        actorId: UUID,
        lock: Boolean = true,
    ): Competition {
        val actor = (if (lock) users.lockById(actorId) else users.findById(actorId).orElse(null))
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = if (lock) competitions.lockById(id) else competitions.findById(id).orElse(null)
        if (competition == null) throw notFound()
        if (!actor.isMaster() && competition.organization?.locked == true) throw notFound()
        if (!actor.isMaster() && actor.organizations.none { it.organization.id == competition.organization?.id && it.role in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER) } &&
            competition.coOrganizers.none { it.id == actorId }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return competition
    }

    internal fun organizationId(competitionId: UUID): UUID? = competitions.findWithOrganization(competitionId)?.organization?.id

    internal fun isOrganizationLocked(competitionId: UUID): Boolean = competitions.findWithOrganization(competitionId)?.organization?.locked == true

    internal fun requireStatus(
        id: UUID,
        vararg allowed: CompetitionStatus,
    ): Competition {
        val competition = competitions.findById(id).orElse(null) ?: throw notFound()
        if (competition.status !in allowed) throw readOnly()
        return competition
    }

    private fun canTransition(
        competition: Competition,
        requested: CompetitionStatus,
    ): Boolean {
        val current = competition.status
        val registrationDeadline = competition.registrationDeadline
        return current == requested ||
            when (current) {
                CompetitionStatus.PLANNING -> {
                    requested == CompetitionStatus.REGISTRATION
                }

                CompetitionStatus.REGISTRATION -> {
                    requested == CompetitionStatus.JUDGING ||
                        (requested == CompetitionStatus.PLANNING && !entries.existsByCompetitionId(competition.id!!))
                }

                CompetitionStatus.JUDGING -> {
                    requested == CompetitionStatus.COMPLETED ||
                        (
                            requested == CompetitionStatus.REGISTRATION && !judgingPlan.hasJudgingBeenDone(competition.id!!) &&
                                (registrationDeadline == null || !registrationDeadline.isBefore(LocalDate.now(ZoneId.of("Europe/Oslo"))))
                        )
                }

                CompetitionStatus.COMPLETED -> {
                    requested == CompetitionStatus.JUDGING || requested == CompetitionStatus.ARCHIVED
                }

                CompetitionStatus.ARCHIVED -> {
                    requested == CompetitionStatus.COMPLETED
                }
            }
    }

    private fun organizer(
        id: UUID,
        lock: Boolean = true,
    ): User {
        val actor = if (lock) users.lockById(id) else users.findById(id).orElse(null)
        if (actor == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (!actor.isMaster() && actor.organizations.none { it.role == OrganizationRole.ADMIN || it.role == OrganizationRole.ORGANIZER }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return actor
    }

    private fun defaultVersion(): StyleGuidelineVersion? {
        val guidelineId = guidelineSettings.defaultGuidelineId() ?: return null
        val versionId = guidelineSettings.defaultVersionId(guidelineId)
        return versionId?.let { versions.findByGuidelineIdAndId(guidelineId, it) }
            ?: versions.findFirstByGuidelineIdOrderByLabelDesc(guidelineId)
    }

    private fun selectedVersions(versionIds: List<UUID>): List<StyleGuidelineVersion> {
        val ids = versionIds.toSet()
        if (ids.size != versionIds.size) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendVersionsUnique"))
        }

        val selected = versions.findAllById(ids)
        if (selected.size != ids.size) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendSelectedVersionMissing"))
        }
        if (selected.distinctBy { it.guideline.id }.size != selected.size) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendOneVersionPerGuideline"))
        }
        return selected
    }

    private fun categoryRestrictions(
        selections: List<CompetitionCategorySelection>,
        versions: List<StyleGuidelineVersion>,
    ): Set<CompetitionStyleCategory> {
        val invalid = { ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidCompetitionCategories")) }
        val selected = selections
        if (selected.size != selections.size || selected.distinctBy { it.versionId }.size != selected.size) throw invalid()
        val versionsById = versions.associateBy { it.id }
        return selected
            .flatMap { selection ->
                val version = versionsById[selection.versionId] ?: throw invalid()
                val numbers = selection.categoryNumbers.toSet()
                if (numbers.isEmpty() || numbers.size != selection.categoryNumbers.size ||
                    !version.categories.map { it.number }.containsAll(numbers)
                ) {
                    throw invalid()
                }
                numbers.map { CompetitionStyleCategory(selection.versionId, it) }
            }.toSet()
    }

    private fun requestedStages(body: CompetitionWrite): List<JudgingStage>? =
        body.judgingStages.takeIf { it.isNotEmpty() }?.let { stages ->
            val selected = stages
            if (selected.isEmpty() || selected.size != stages.size || selected != selected.distinct().sorted()) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidStages"))
            }
            selected
        }

    private fun save(competition: Competition): CompetitionDetails {
        val saved = persist(competition, syncSites = true)
        val competitionId = checkNotNull(saved.id)
        return saved.toDetails(
            guidelineSettings.defaultGuidelineId(),
            entries.existsByCompetitionId(competitionId),
            judgingPlan.hasJudgingBeenDone(competitionId),
        )
    }

    private fun persist(
        competition: Competition,
        syncSites: Boolean = false,
    ): Competition =
        try {
            competitions.saveAndFlush(competition).also {
                if (syncSites) judgingPlan.syncSites(checkNotNull(it.id))
            }
        } catch (exception: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendSelectedVersionsChanged"), exception)
        }

    private fun Competition.toDetails(
        defaultId: UUID?,
        hasEntries: Boolean,
        hasJudgingBeenDone: Boolean,
    ) = CompetitionDetails(
        organization?.id,
        openToAllBrewers,
        checkNotNull(id),
        organizer?.id,
        name,
        eventDate,
        description,
        styleVersions
            .map { version ->
                val versionId = checkNotNull(version.id)
                val categories = styleCategories.filter { it.versionId == versionId }.map { it.categoryNumber }.sorted()
                CompetitionStyleVersion(
                    checkNotNull(version.guideline.id),
                    version.guideline.name,
                    versionId,
                    version.label,
                    categories,
                )
            }.sortedWith(compareBy({ it.guidelineId != defaultId }, { it.guidelineName })),
        coOrganizers.map { checkNotNull(it.id) }.sorted(),
        stages(),
        advances(JudgingStage.PRELIMINARY),
        advances(JudgingStage.CATEGORY_FINAL),
        registrationDeadline,
        shareCategoryReviews,
        showJudgeNames,
        status,
        hasEntries,
        hasJudgingBeenDone,
    )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)

    private fun readOnly() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionReadOnly"))

    private fun invalidStatus() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionStatusTransition"))
}
