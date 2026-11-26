package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionStyleVersion
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.CompetitionOrganizer
import no.bryggerkonkurranse.model.CompetitionOrganizers
import no.bryggerkonkurranse.model.CompetitionOrganizersWrite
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
        val competition = Competition(actor, body.name.trim(), body.eventDate, body.description?.trim())
        configureRounds(competition, body)
        val selected = body.styleVersionIds?.let(::selectedVersions) ?: listOfNotNull(defaultVersion())
        competition.styleVersions.addAll(selected)
        return save(competition)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(id: UUID, actorId: UUID, body: CompetitionWrite): CompetitionDetails {
        val competition = manageableCompetition(id, actorId)
        val oldStages = competition.judgingStages
        val oldPreliminary = competition.preliminaryAdvances
        val oldCategoryFinal = competition.categoryFinalAdvances
        configureRounds(competition, body)
        if ((oldStages != competition.judgingStages || oldPreliminary != competition.preliminaryAdvances ||
                oldCategoryFinal != competition.categoryFinalAdvances) && judgingPlan.rounds(id).isNotEmpty()
        ) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStagesLocked"))
        }
        val selected = body.styleVersionIds?.let(::selectedVersions) ?: competition.styleVersions.toList()
        val selectedIds = selected.map { it.id }.toSet()
        if (!selectedIds.containsAll(entries.findUsedVersionIds(id))) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByEntry"))
        }
        competition.name = body.name.trim()
        competition.eventDate = body.eventDate
        competition.description = body.description?.trim()
        competition.styleVersions.retainAll(selected.toSet())
        competition.styleVersions.addAll(selected)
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

    private fun configureRounds(competition: Competition, body: CompetitionWrite) {
        body.judgingStages?.let { stages ->
            val selected = stages.filterNotNull()
            if (selected.isEmpty() || selected.size != stages.size || selected != selected.distinct().sorted()) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidStages"))
            }
            competition.judgingStages = selected.joinToString(",") { it.name }
        }
        body.preliminaryAdvances?.let { competition.preliminaryAdvances = it }
        body.categoryFinalAdvances?.let { competition.categoryFinalAdvances = it }
    }

    private fun save(competition: Competition): CompetitionDetails =
        try {
            competitions.saveAndFlush(competition).toDetails().also { judgingPlan.syncSites(it.id) }
        } catch (exception: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendSelectedVersionsChanged"), exception)
        }

    private fun Competition.toDetails(defaultId: UUID? = guidelineSettings.defaultGuidelineId()) = CompetitionDetails(
        checkNotNull(id), organizer?.id, name, eventDate, description,
        styleVersions.map {
            CompetitionStyleVersion(checkNotNull(it.guideline.id), it.guideline.name, checkNotNull(it.id), it.label)
        }.sortedWith(compareBy({ it.guidelineId != defaultId }, { it.guidelineName })),
        coOrganizers.map { checkNotNull(it.id) }.sorted(),
        stages(), preliminaryAdvances, categoryFinalAdvances,
    )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
