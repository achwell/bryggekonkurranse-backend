package no.bryggerkonkurranse.service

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
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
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
) {
    fun list(actorId: UUID): List<CompetitionDetails> {
        user(actorId)
        val defaultId = guidelineSettings.defaultGuidelineId()
        return competitions.findAllByOrderByNameAsc().map { it.toDetails(defaultId) }
    }

    fun get(id: UUID, actorId: UUID): CompetitionDetails = visibleCompetition(id, actorId).toDetails()

    internal fun visibleCompetition(id: UUID, actorId: UUID): Competition {
        user(actorId)
        return competitions.findDetailsById(id) ?: throw notFound()
    }

    private fun user(id: UUID): User =
        users.findById(id).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }

    @Transactional
    fun create(actorId: UUID, body: CompetitionWrite): CompetitionDetails {
        val actor = organizer(actorId)
        val competition = Competition(
            actor, body.name.trim(), body.eventDate, body.description?.trim(), body.registrationDeadline,
            body.shareCategoryReviews ?: false, body.showJudgeNames ?: false,
        )
        competition.configureStages(
            requestedStages(body) ?: JudgingStage.entries,
            body.preliminaryAdvances ?: 1,
            body.categoryFinalAdvances ?: 1,
        )
        val selected = body.styleVersionIds?.let(::selectedVersions) ?: listOfNotNull(defaultVersion())
        competition.styleVersions.addAll(selected)
        val restrictions = categoryRestrictions(body.styleCategorySelections.orEmpty(), selected)
        if (restrictions.isNotEmpty()) persist(competition)
        competition.styleCategories.addAll(restrictions)
        return save(competition)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(id: UUID, actorId: UUID, body: CompetitionWrite): CompetitionDetails {
        val competition = manageableCompetition(id, actorId)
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
        val selected = body.styleVersionIds?.let(::selectedVersions) ?: competition.styleVersions.toList()
        val selectedIds = selected.map { it.id }.toSet()
        if (!selectedIds.containsAll(entries.findUsedVersionIds(id))) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByEntry"))
        }
        val restrictions = body.styleCategorySelections?.let { categoryRestrictions(it, selected) }
            ?: competition.styleCategories.filter { it.versionId in selectedIds }.toSet()
        val restrictedVersions = restrictions.map { it.versionId }.toSet()
        if (restrictedVersions.isNotEmpty() && entries.findUsedCategories(id).any {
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
    fun delete(id: UUID, actorId: UUID) {
        val competition = manageableCompetition(id, actorId)
        if (entries.existsByCompetitionId(id)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionHasEntries"))
        }
        competitions.delete(competition)
    }

    fun organizers(id: UUID, actorId: UUID): CompetitionOrganizers {
        val competition = organizerManagementCompetition(id, actorId, lock = false)
        val candidates = (users.findAllWithRole(Role.ORGANIZER) + competition.coOrganizers)
            .distinctBy { it.id }
            .filter { it.id != competition.organizer?.id }
            .sortedWith(compareBy({ it.displayName }, { it.id }))
        return CompetitionOrganizers(
            candidates.map { CompetitionOrganizer(checkNotNull(it.id), it.displayName, Role.ORGANIZER in it.roles) },
            competition.coOrganizers.map { checkNotNull(it.id) }.sorted(),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun updateOrganizers(id: UUID, actorId: UUID, body: CompetitionOrganizersWrite) {
        val competition = organizerManagementCompetition(id, actorId)
        val ids = body.organizerIds.toSet()
        if (ids.size != body.organizerIds.size || competition.organizer?.id in ids) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidOrganizers"))
        }
        val selected = users.findAllById(ids)
        val existing = competition.coOrganizers.map { it.id }.toSet()
        if (selected.size != ids.size || selected.any { Role.ORGANIZER !in it.roles && it.id !in existing }) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendSelectOrganizers"))
        }
        competition.coOrganizers.retainAll(selected.toSet())
        competition.coOrganizers.addAll(selected)
        competitions.saveAndFlush(competition)
    }

    private fun organizerManagementCompetition(id: UUID, actorId: UUID, lock: Boolean = true): Competition {
        val competition = manageableCompetition(id, actorId, lock)
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (Role.ADMIN !in actor.roles && competition.organizer?.id != actorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return competition
    }

    internal fun manageableCompetition(id: UUID, actorId: UUID, lock: Boolean = true): Competition {
        val actor = organizer(actorId, lock)
        val competition = if (lock) competitions.lockById(id) else competitions.findById(id).orElse(null)
        if (competition == null) throw notFound()
        if (Role.ADMIN !in actor.roles && competition.organizer?.id != actorId &&
            competition.coOrganizers.none { it.id == actorId }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return competition
    }

    private fun organizer(id: UUID, lock: Boolean = true): User {
        val actor = if (lock) users.lockById(id) else users.findById(id).orElse(null)
        if (actor == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (Role.ADMIN !in actor.roles && Role.ORGANIZER !in actor.roles) {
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

    private fun selectedVersions(versionIds: List<UUID?>): List<StyleGuidelineVersion> {
        val ids = versionIds.filterNotNull().toSet()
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
        selections: List<CompetitionCategorySelection?>, versions: List<StyleGuidelineVersion>,
    ): Set<CompetitionStyleCategory> {
        val invalid = { ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidCompetitionCategories")) }
        val selected = selections.filterNotNull()
        if (selected.size != selections.size || selected.distinctBy { it.versionId }.size != selected.size) throw invalid()
        val versionsById = versions.associateBy { it.id }
        return selected.flatMap { selection ->
            val version = versionsById[selection.versionId] ?: throw invalid()
            val numbers = selection.categoryNumbers.filterNotNull().toSet()
            if (numbers.isEmpty() || numbers.size != selection.categoryNumbers.size ||
                !version.categories.map { it.number }.containsAll(numbers)
            ) throw invalid()
            numbers.map { CompetitionStyleCategory(selection.versionId, it) }
        }.toSet()
    }

    private fun requestedStages(body: CompetitionWrite): List<JudgingStage>? =
        body.judgingStages?.let { stages ->
            val selected = stages.filterNotNull()
            if (selected.isEmpty() || selected.size != stages.size || selected != selected.distinct().sorted()) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidStages"))
            }
            selected
        }

    private fun save(competition: Competition): CompetitionDetails =
        persist(competition, syncSites = true).toDetails()

    private fun persist(competition: Competition, syncSites: Boolean = false): Competition =
        try {
            competitions.saveAndFlush(competition).also {
                if (syncSites) judgingPlan.syncSites(checkNotNull(it.id))
            }
        } catch (exception: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendSelectedVersionsChanged"), exception)
        }

    private fun Competition.toDetails(defaultId: UUID? = guidelineSettings.defaultGuidelineId()) = CompetitionDetails(
        checkNotNull(id), organizer?.id, name, eventDate, description,
        styleVersions.map { version ->
            val versionId = checkNotNull(version.id)
            val categories = styleCategories.filter { it.versionId == versionId }.map { it.categoryNumber }.sorted()
            CompetitionStyleVersion(
                checkNotNull(version.guideline.id), version.guideline.name, versionId, version.label,
                categories.takeIf { it.isNotEmpty() },
            )
        }.sortedWith(compareBy({ it.guidelineId != defaultId }, { it.guidelineName })),
        coOrganizers.map { checkNotNull(it.id) }.sorted(),
        stages(), advances(JudgingStage.PRELIMINARY), advances(JudgingStage.CATEGORY_FINAL), registrationDeadline,
        shareCategoryReviews, showJudgeNames,
    )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
