package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionStyleCategory
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionArchiveAccess
import no.bryggerkonkurranse.model.CompetitionCategorySelection
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionOrganizer
import no.bryggerkonkurranse.model.CompetitionOrganizers
import no.bryggerkonkurranse.model.CompetitionOrganizersWrite
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompetitionStyleVersion
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Sort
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
    private val assignments: JudgingAssignmentRepository,
) {
    internal data class VisibleCompetitionContext(
        val competition: Competition,
        val actor: User,
    )

    fun judgeAssignmentCompetitionIds(actorId: UUID): Set<UUID> {
        user(actorId)
        return assignments.findAssignedCompetitionIds(actorId)
    }

    fun archiveAccess(
        actorId: UUID,
        organizationId: UUID?,
    ): List<CompetitionArchiveAccess> {
        val actor = user(actorId)
        if (organizationId != null && !actor.isMaster() &&
            actor.organizations.none { it.organization.id == organizationId }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val archived =
            competitions.findAllByOrderByNameAsc().filter {
                it.status == CompetitionStatus.ARCHIVED && it.organization?.locked != true &&
                    (actor.isMaster() || it.openToAllBrewers || (organizationId != null && it.organization?.id == organizationId))
            }
        val ids = archived.mapNotNull { it.id }.toSet()
        if (ids.isEmpty()) return emptyList()
        val brewerIds = entries.findCompetitionIdsForBrewer(actorId, ids)
        val judgedIds = assignments.findJudgedCompetitionIds(actorId).intersect(ids)
        val adminOrganizations =
            actor.organizations
                .filter { it.role == OrganizationRole.ADMIN }
                .map { it.organization.id }
                .toSet()
        return archived.map { competition ->
            val id = checkNotNull(competition.id)
            CompetitionArchiveAccess(
                id,
                actor.isMaster() || competition.organization?.id?.let { it in adminOrganizations } == true || id in brewerIds ||
                    id in judgedIds,
            )
        }
    }

    fun list(
        actorId: UUID,
        organizationId: UUID?,
    ): List<CompetitionDetails> {
        val actor = user(actorId)
        if (organizationId != null && !actor.isMaster() &&
            actor.organizations.none { it.organization.id == organizationId }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val defaultId = guidelineSettings.defaultGuidelineId()
        val allCompetitions =
            competitions.findAllByOrderByNameAsc().filter {
                it.organization?.locked != true &&
                    (actor.isMaster() || it.openToAllBrewers || (organizationId != null && it.organization?.id == organizationId))
            }
        if (allCompetitions.isEmpty()) return emptyList()
        val competitionIds = allCompetitions.mapNotNull { it.id }.toSet()
        val competitionIdsWithEntries = entries.findCompetitionIdsWithEntries(competitionIds)
        val competitionIdsWithJudgingDone = judgingPlan.competitionsWithJudgingDone(competitionIds)
        val brewerIds = entries.findCompetitionIdsForBrewer(actorId, competitionIds)
        val judgedIds = assignments.findJudgedCompetitionIds(actorId)
        val adminOrganizations =
            actor.organizations
                .filter { it.role == OrganizationRole.ADMIN }
                .map { it.organization.id }
                .toSet()
        return allCompetitions
            .filter { competition ->
                competition.status != CompetitionStatus.ARCHIVED || actor.isMaster() ||
                    competition.organization?.id?.let { it in adminOrganizations } == true ||
                    competition.id in brewerIds || competition.id in judgedIds
            }.map { competition ->
                val competitionId = checkNotNull(competition.id)
                competition.toDetails(
                    defaultId,
                    competitionId in competitionIdsWithEntries,
                    competitionId in competitionIdsWithJudgingDone,
                )
            }
    }

    fun listPage(
        actorId: UUID,
        organizationId: UUID?,
        query: ListPageQuery,
        archived: Boolean?,
    ): PagedList<CompetitionDetails> {
        val actor = user(actorId)
        val memberships = actor.organizations
        if (organizationId != null && !actor.isMaster() && memberships.none { it.organization.id == organizationId }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        val organizationIds = memberships.mapNotNull { it.organization.id }.toSet().ifEmpty { setOf(UUID(0, 0)) }
        val adminOrganizationIds = memberships.filter { it.role == OrganizationRole.ADMIN }.mapNotNull { it.organization.id }.toSet().ifEmpty { setOf(UUID(0, 0)) }
        val fields = mapOf("name" to "name", "date" to "eventDate")
        val pageable = query.pageable(fields, "name").let { pageable ->
            org.springframework.data.domain.PageRequest.of(
                pageable.pageNumber,
                pageable.pageSize,
                pageable.sort.and(Sort.by("id")),
            )
        }
        val page = competitions.findVisiblePageIds(
            master = actor.isMaster(),
            organizationIds = organizationIds,
            adminOrganizationIds = adminOrganizationIds,
            organizationId = organizationId,
            actorId = actorId,
            search = query.search.trim(),
            archived = archived,
            pageable = pageable,
        )
        val ids = page.content
        val details = competitions.findDetailsByIds(ids).associateBy { checkNotNull(it.id) }
        val defaultId = guidelineSettings.defaultGuidelineId()
        val hasEntries = entries.findCompetitionIdsWithEntries(ids.toSet())
        val hasJudging = judgingPlan.competitionsWithJudgingDone(ids.toSet())
        return PagedList(
            items = ids.mapNotNull(details::get).map { competition ->
                val id = checkNotNull(competition.id)
                competition.toDetails(defaultId, id in hasEntries, id in hasJudging)
            },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    fun get(
        id: UUID,
        actorId: UUID,
    ): CompetitionDetails {
        val competition = visibleCompetition(id = id, actorId = actorId).competition
        return competition.toDetails(
            guidelineSettings.defaultGuidelineId(),
            entries.existsByCompetitionId(id),
            judgingPlan.hasJudgingBeenDone(id),
        )
    }

    internal fun visibleCompetition(
        id: UUID,
        actorId: UUID,
    ): VisibleCompetitionContext {
        val actor = users.findWithRolesAndOrganizationsById(actorId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = competitions.findDetailsById(id) ?: throw notFound()
        if (competition.organization?.locked == true) throw notFound()
        if (!actor.isMaster() && !competition.openToAllBrewers &&
            actor.organizations.none { it.organization.id == competition.organization?.id }
        ) {
            throw notFound()
        }
        return VisibleCompetitionContext(competition = competition, actor = actor)
    }

    private fun user(id: UUID): User = users.findById(id).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }

    private fun organization(
        actorId: UUID,
        requestedId: UUID?,
    ): Organization {
        val actor = user(actorId)
        if (actor.isMaster()) {
            return (
                requestedId?.let { organizations.findById(it).orElse(null)?.takeUnless { org -> org.locked } }
                    ?: organizations.findAll().filterNot { it.locked }.minByOrNull { it.name }
            )
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        val membership = actor.organizations.firstOrNull { requestedId == null || it.organization.id == requestedId }
        if (membership == null || membership.organization.locked ||
            membership.role !in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER)
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return membership.organization
    }

    @Transactional
    fun create(
        actorId: UUID,
        body: CompetitionWrite,
    ): CompetitionDetails {
        val actor = user(actorId)
        val source = body.copyFromCompetitionId?.let { sourceId -> manageableCompetition(id = sourceId, actorId = actorId) }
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
                organization = organization(actorId = actorId, requestedId = body.organizationId),
                openToAllBrewers = body.openToAllBrewers,
            )
        competition.configureStages(
            stages = source?.stages() ?: (requestedStages(body = body) ?: JudgingStage.entries),
            preliminaryAdvances = source?.advances(JudgingStage.PRELIMINARY) ?: body.preliminaryAdvances ?: 1,
            categoryFinalAdvances = source?.advances(JudgingStage.CATEGORY_FINAL) ?: body.categoryFinalAdvances ?: 1,
        )
        val selected =
            source?.styleVersions?.toList()
                ?: body.styleVersionIds.takeIf { it.isNotEmpty() }?.let(::selectedVersions)
                ?: listOfNotNull(defaultVersion())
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
                ?: categoryRestrictions(selections = body.styleCategorySelections, versions = selected)
        if (restrictions.isNotEmpty()) persist(competition)
        competition.styleCategories.addAll(restrictions)
        val created = save(competition)
        source?.id?.let { sourceId -> judgingPlan.copySetup(sourceCompetitionId = sourceId, targetCompetitionId = created.id) }
        return created
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(
        id: UUID,
        actorId: UUID,
        body: CompetitionWrite,
    ): CompetitionDetails {
        val competition = manageableCompetition(id = id, actorId = actorId)
        competition.organization = organization(actorId = actorId, requestedId = body.organizationId)
        competition.openToAllBrewers = body.openToAllBrewers
        val requestedStatus = body.status
        if (!canTransition(competition = competition, requested = requestedStatus)) throw invalidStatus()
        val rounds by lazy { judgingPlan.rounds(id, includePanelMembers = false) }
        val oldStages = competition.stages()
        val oldPreliminary = competition.advances(JudgingStage.PRELIMINARY)
        val oldCategoryFinal = competition.advances(JudgingStage.CATEGORY_FINAL)
        val stages = requestedStages(body = body) ?: oldStages
        val preliminary = body.preliminaryAdvances ?: oldPreliminary
        val categoryFinal = body.categoryFinalAdvances ?: oldCategoryFinal
        updateStagesIfNeeded(
            competition = competition,
            rounds = rounds,
            stages = stages,
            preliminary = preliminary,
            categoryFinal = categoryFinal,
            oldStages = oldStages,
            oldPreliminary = oldPreliminary,
            oldCategoryFinal = oldCategoryFinal,
        )
        val selected = selectedVersions(versionIds = body.styleVersionIds)
        val selectedIds = selected.map { it.id }.toSet()
        if (!selectedIds.containsAll(entries.findUsedVersionIds(id))) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByEntry"))
        }
        val restrictions = categoryRestrictions(selections = body.styleCategorySelections, versions = selected)
        validateEditableFields(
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
            if (judgingPlan.hasSiteForVersionsAndIds(competitionId = id, versionIds = removedVersions.toSet(), siteIds = sitesWithRounds)) {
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

    private fun updateStagesIfNeeded(
        competition: Competition,
        rounds: List<no.bryggerkonkurranse.model.JudgingRound>,
        stages: List<JudgingStage>,
        preliminary: Int,
        categoryFinal: Int,
        oldStages: List<JudgingStage>,
        oldPreliminary: Int,
        oldCategoryFinal: Int,
    ) {
        if (stages == oldStages && preliminary == oldPreliminary && categoryFinal == oldCategoryFinal) return
        if (rounds.isNotEmpty()) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStagesLocked"))
        competition.configureStages(stages = stages, preliminaryAdvances = preliminary, categoryFinalAdvances = categoryFinal)
    }

    private fun validateEditableFields(
        competition: Competition,
        body: CompetitionWrite,
        selectedIds: Set<UUID?>,
        restrictions: Set<CompetitionStyleCategory>,
        stages: List<JudgingStage>,
        preliminary: Int,
        categoryFinal: Int,
        oldStages: List<JudgingStage>,
        oldPreliminary: Int,
        oldCategoryFinal: Int,
    ) {
        val currentVersionIds = competition.styleVersions.mapNotNull { it.id }.toSet()
        val unchangedCore =
            body.name == competition.name && body.eventDate == competition.eventDate &&
                body.description == competition.description && body.registrationDeadline == competition.registrationDeadline
        when (competition.status) {
            CompetitionStatus.PLANNING -> {
                Unit
            }

            CompetitionStatus.REGISTRATION -> {
                if (!unchangedCore || selectedIds != currentVersionIds || restrictions != competition.styleCategories) throw readOnly()
            }

            CompetitionStatus.JUDGING, CompetitionStatus.COMPLETED, CompetitionStatus.ARCHIVED -> {
                val unchanged =
                    unchangedCore && selectedIds == currentVersionIds && restrictions == competition.styleCategories &&
                        stages == oldStages && preliminary == oldPreliminary && categoryFinal == oldCategoryFinal &&
                        (body.shareCategoryReviews == null || body.shareCategoryReviews == competition.shareCategoryReviews) &&
                        (body.showJudgeNames == null || body.showJudgeNames == competition.showJudgeNames)
                if (!unchanged) throw readOnly()
            }
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun delete(
        id: UUID,
        actorId: UUID,
    ) {
        val competition = manageableCompetition(id = id, actorId = actorId)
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
        val competition = organizerManagementCompetition(id = id, actorId = actorId, lock = false)
        val candidates =
            (
                users.findAllWithOrganizationRole(OrganizationRole.ORGANIZER, checkNotNull(competition.organization?.id)) +
                    competition.coOrganizers
            ).distinctBy { it.id }
                .filter { it.id != competition.organizer?.id }
                .sortedWith(compareBy({ it.displayName }, { it.id }))
        return CompetitionOrganizers(
            candidates.map {
                CompetitionOrganizer(
                    id = checkNotNull(it.id),
                    name = it.displayName,
                    active =
                        it.organizations.any { membership ->
                            membership.organization.id == competition.organization?.id && membership.role == OrganizationRole.ORGANIZER
                        },
                )
            },
            competition.coOrganizers.map { checkNotNull(it.id) }.sorted(),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun updateOrganizers(
        id: UUID,
        actorId: UUID,
        body: CompetitionOrganizersWrite,
    ) {
        val competition = organizerManagementCompetition(id = id, actorId = actorId)
        if (competition.status != CompetitionStatus.PLANNING) throw readOnly()
        val ids = body.organizerIds.toSet()
        if (ids.size != body.organizerIds.size || competition.organizer?.id in ids) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidOrganizers"))
        }
        val selected = users.findAllById(ids)
        val existing = competition.coOrganizers.map { it.id }.toSet()
        if (selected.size != ids.size ||
            selected.any {
                it.organizations.none { m -> m.organization.id == competition.organization?.id && m.role == OrganizationRole.ORGANIZER } &&
                    it.id !in existing
            }
        ) {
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
        val competition = manageableCompetition(id = id, actorId = actorId, lock = lock)
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (!actor.isMaster() &&
            actor.organizations.none {
                it.organization.id == competition.organization?.id && it.role in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER)
            }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return competition
    }

    internal fun manageableCompetition(
        id: UUID,
        actorId: UUID,
        lock: Boolean = true,
    ): Competition {
        val actor =
            (if (lock) users.lockWithRolesAndOrganizationsById(actorId) else users.findWithRolesAndOrganizationsById(actorId))
                ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        val competition = if (lock) competitions.lockByIdWithOrganization(id) else competitions.findWithOrganization(id)
        if (competition == null) throw notFound()
        if (!actor.isMaster() && competition.organization?.locked == true) throw notFound()
        if (!actor.isMaster() &&
            actor.organizations.none {
                it.organization.id == competition.organization?.id && it.role in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER)
            } &&
            competition.coOrganizers.none { it.id == actorId }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return competition
    }

    internal fun requireStatus(
        id: UUID,
        vararg allowed: CompetitionStatus,
    ): Competition {
        val competition = competitions.findById(id).orElse(null) ?: throw notFound()
        return requireCompetitionStatus(competition, *allowed)
    }

    internal fun requireCompetitionStatus(
        competition: Competition,
        vararg allowed: CompetitionStatus,
    ): Competition {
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
        if (selections.distinctBy { it.versionId }.size != selections.size) throw invalid()
        val versionsById = versions.associateBy { it.id }
        return selections
            .flatMap { (val versionId, val categoryNumbers) ->
                val version = versionsById[versionId] ?: throw invalid()
                val numbers = categoryNumbers.toSet()
                if (numbers.isEmpty() || numbers.size != categoryNumbers.size ||
                    !version.categories.map { it.number }.containsAll(numbers)
                ) {
                    throw invalid()
                }
                numbers.map { categoryNumber ->
                    CompetitionStyleCategory(versionId = versionId, categoryNumber = categoryNumber)
                }
            }.toSet()
    }

    private fun requestedStages(body: CompetitionWrite): List<JudgingStage>? =
        body.judgingStages.takeIf { it.isNotEmpty() }?.let { stages ->
            if (stages != stages.distinct().sorted()) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidStages"))
            }
            stages
        }

    private fun save(competition: Competition): CompetitionDetails {
        val saved = persist(competition = competition, syncSites = true)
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
        organizationId = organization?.id,
        openToAllBrewers = openToAllBrewers,
        id = checkNotNull(id),
        organizerId = organizer?.id,
        name = name,
        eventDate = eventDate,
        description = description,
        styleVersions =
            styleVersions
                .map { version ->
                    val versionId = checkNotNull(version.id)
                    val categories = styleCategories.filter { it.versionId == versionId }.map { it.categoryNumber }.sorted()
                    CompetitionStyleVersion(
                        guidelineId = checkNotNull(version.guideline.id),
                        guidelineName = version.guideline.name,
                        versionId = versionId,
                        versionLabel = version.label,
                        categoryNumbers = categories,
                    )
                }.sortedWith(compareBy({ it.guidelineId != defaultId }, { it.guidelineName })),
        coOrganizerIds = coOrganizers.map { checkNotNull(it.id) }.sorted(),
        judgingStages = stages(),
        preliminaryAdvances = advances(JudgingStage.PRELIMINARY),
        categoryFinalAdvances = advances(JudgingStage.CATEGORY_FINAL),
        registrationDeadline = registrationDeadline,
        shareCategoryReviews = shareCategoryReviews,
        showJudgeNames = showJudgeNames,
        status = status,
        hasEntries = hasEntries,
        hasJudgingBeenDone = hasJudgingBeenDone,
    )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)

    private fun readOnly() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionReadOnly"))

    private fun invalidStatus() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionStatusTransition"))
}
