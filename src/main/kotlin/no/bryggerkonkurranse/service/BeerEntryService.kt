package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundQueryRepository
import no.bryggerkonkurranse.mapper.toModel

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.EntryMeasurements
import no.bryggerkonkurranse.entity.RecordedEntryField
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.BaseStyleChoice
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryStyle
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.EntryFieldOptions
import no.bryggerkonkurranse.model.EntryFieldValue
import no.bryggerkonkurranse.model.EntryStyleOption
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.EntryStyleRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

private val bjcpProductCode = Regex("[MC]\\d+[A-Z]")

internal fun requireOpenRegistration(
    deadline: LocalDate?,
    clock: Clock,
) {
    if (deadline != null && LocalDate.now(clock).isAfter(deadline)) {
        throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRegistrationDeadlinePassed"))
    }
}

@Service
@Transactional(readOnly = true)
class BeerEntryService(
    private val entries: BeerEntryRepository,
    private val competitions: CompetitionRepository,
    private val users: UserRepository,
    private val guidelines: StyleGuidelineRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val styles: EntryStyleRepository,
    private val roundQueries: JudgingRoundQueryRepository,
    private val roundDetailRepository: JudgingRoundDetailsRepository,
    private val judgingPanels: JudgingPanelRepository,
    private val assignments: JudgingAssignmentRepository,
    private val clock: Clock,
) {
    fun list(
        competitionId: UUID,
        brewerId: UUID,
    ): List<BeerEntryDetails> {
        requireBrewer(users.findById(brewerId).orElse(null))
        if (!competitions.existsById(competitionId)) throw notFound()
        return entries
            .findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(competitionId, brewerId)
            .map { it.toDetails() }
    }

    fun listPage(
        competitionId: UUID,
        brewerId: UUID,
        query: ListPageQuery,
    ): PagedList<BeerEntryDetails> {
        requireBrewer(users.findById(brewerId).orElse(null))
        if (!competitions.existsById(competitionId)) throw notFound()
        val fields = mapOf("name" to "name", "style" to "catalogStyle.name")
        val requestedPageable = query.pageable(fields, "name")
        val page = entries.findPageIdsByCompetitionIdAndBrewerId(
            competitionId = competitionId,
            brewerId = brewerId,
            search = query.search.trim(),
            pageable = PageRequest.of(
                requestedPageable.pageNumber,
                requestedPageable.pageSize,
                requestedPageable.sort.and(Sort.by("id")),
            ),
        )
        val byId = entries.findAllWithDetailsByIdIn(page.content).associateBy { checkNotNull(it.id) }
        return PagedList(
            items = page.content.mapNotNull(byId::get).map { it.toDetails() },
            page = page.number,
            size = page.size,
            totalItems = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    fun listStyles(
        competitionId: UUID,
        brewerId: UUID,
    ): List<EntryStyleOption> {
        requireBrewer(users.findById(brewerId).orElse(null))
        val competition = competitions.findDetailsById(competitionId) ?: throw notFound()
        val versions = versionIds(competition)
        if (versions.isEmpty()) return emptyList()
        return styles
            .listForVersions(versions, guidelineSettings.defaultGuidelineId())
            .filter { (val versionId, val categoryNumber) -> competition.allowsCategory(versionId, categoryNumber) }
    }

    fun fieldOptions(
        competitionId: UUID,
        brewerId: UUID,
        styleId: UUID,
        entryId: UUID?,
    ): EntryFieldOptions {
        requireBrewer(users.findById(brewerId).orElse(null))
        val competition = competitions.findDetailsById(competitionId) ?: throw notFound()
        val entry = entryId?.let { ownEntry(competitionId = competitionId, brewerId = brewerId, entryId = it) }
        val style = entry?.catalogStyle?.takeIf { it.id == styleId } ?: resolveStyle(competition = competition, styleId = styleId)
        val fields = style.entryFields
        val versionId = checkNotNull(style.category.version.id)
        val choices = if (fields.any { it.type == StyleEntryFieldType.BASE_STYLE }) styles.baseStyles(versionId) else emptyList()
        return EntryFieldOptions(fields = fields.map { it.toModel() }, baseStyles = choices)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun create(
        competitionId: UUID,
        brewerId: UUID,
        body: BeerEntryWrite,
    ): BeerEntryDetails {
        val brewer = requireBrewer(users.lockById(brewerId))
        val competition = lockCompetition(competitionId)
        requireEntryRegistration(competition)
        requireOpenRegistration(competition.registrationDeadline)
        val rounds = roundDetailRepository.rounds(competitionId, includePanelMembers = false)
        if (rounds.any { it.stage != competition.stages().first() } ||
            (rounds.isNotEmpty() && competition.stages().first() != JudgingStage.PRELIMINARY)
        ) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntriesClosed"))
        }
        val style = resolveStyle(competition = competition, styleId = body.styleId, lock = true)
        requireNoJudgeAssignment(competitionId = competitionId, brewerId = brewerId, category = style.category(), rounds = rounds)
        val entry =
            BeerEntry(
                competition = competition,
                brewer = brewer,
                name = body.name.trim(),
                description = body.description?.trim(),
                catalogStyle = style,
            )
        entry.measurements = body.measurements(type = entry.beverageType, required = true)
        entry.fieldValues.addAll(recordFields(style = style, submitted = body.fieldValues))
        return entries.saveAndFlush(entry).toDetails().also { judgingPanels.syncSites(competitionId) }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(
        competitionId: UUID,
        brewerId: UUID,
        entryId: UUID,
        body: BeerEntryWrite,
    ): BeerEntryDetails {
        requireBrewer(users.lockById(brewerId))
        val competition = lockCompetition(competitionId)
        requireEntryRegistration(competition)
        val entry = ownEntry(competitionId = competitionId, brewerId = brewerId, entryId = entryId)
        requireOpenRegistration(competition.registrationDeadline)
        if (entry.catalogStyle.id != body.styleId) {
            if (roundQueries.entryIsScheduled(entryId)) {
                throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleLockedAfterScheduled"))
            }
            val rounds =
                if (competition.stages().first() != JudgingStage.PRELIMINARY) {
                    roundDetailRepository.rounds(competitionId, includePanelMembers = false)
                } else {
                    null
                }
            if (!rounds.isNullOrEmpty()) {
                throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleLockedAfterFinal"))
            }
            val style = resolveStyle(competition = competition, styleId = body.styleId, lock = true)
            if (style.category() != entry.catalogStyle.category()) {
                requireNoJudgeAssignment(
                    competitionId = competitionId,
                    brewerId = brewerId,
                    category = style.category(),
                    rounds = rounds ?: roundDetailRepository.rounds(competitionId, includePanelMembers = false),
                )
            }
            val recorded = recordFields(style = style, submitted = body.fieldValues)
            if (entry.fieldValues.isNotEmpty()) {
                entry.fieldValues.clear()
                entries.flush()
            }
            entry.fieldValues.addAll(recorded)
            entry.changeStyle(style)
            entry.measurements = body.measurements(type = entry.beverageType, required = true)
            entries.flush()
            judgingPanels.syncSites(competitionId)
        } else {
            entry.measurements = body.measurements(type = entry.beverageType, required = false) ?: entry.measurements
            if (body.fieldValues.isNotEmpty() || entry.fieldValues.isEmpty()) {
                guidelines.lockByStyleId(body.styleId)
                val recorded = recordFields(style = entry.catalogStyle, submitted = body.fieldValues)
                entry.fieldValues.clear()
                entry.fieldValues.addAll(recorded)
            }
        }
        entry.name = body.name.trim()
        entry.description = body.description?.trim()
        return entry.toDetails()
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun delete(
        competitionId: UUID,
        brewerId: UUID,
        entryId: UUID,
    ) {
        requireBrewer(users.lockById(brewerId))
        val competition = lockCompetition(competitionId)
        requireEntryRegistration(competition)
        val entry = ownEntry(competitionId = competitionId, brewerId = brewerId, entryId = entryId)
        requireOpenRegistration(competition.registrationDeadline)
        entries.delete(entry)
        entries.flush()
        judgingPanels.syncSites(competitionId)
    }

    private fun recordFields(
        style: BeerStyle,
        submitted: Map<UUID, String?>,
    ): List<RecordedEntryField> {
        val styleId = checkNotNull(style.id)
        val fields = style.entryFields
        if (!fields.map { it.id }.toSet().containsAll(submitted.keys)) {
            throw invalidFields(backendText("backendEntryFieldsWrongStyle"))
        }
        val guidelineId = style.category.version.guideline.id
        return fields.map { (val id1 = id, val label, val type, val required) ->
            val value = submitted[id1]?.trim()?.takeIf { it.isNotEmpty() }
            if (value == null && required) throw invalidFields(backendText("backendEntryFieldRequired", "field" to label))
            if (value != null && value.length > 4000) throw invalidFields(backendText("backendEntryFieldTooLong", "field" to label))
            if (value == null || type == StyleEntryFieldType.TEXT) {
                RecordedEntryField(styleId = styleId, fieldId = id1, value = value)
            } else {
                val id =
                    runCatching { UUID.fromString(value) }
                        .getOrNull()
                        ?.takeIf { it.toString().equals(value, ignoreCase = true) }
                        ?: throw invalidFields(backendText("backendEntryFieldStyleInvalid", "field" to label))
                val baseStyle =
                    styles.findStyleById(id)?.takeIf { it.category.version.guideline.id == guidelineId }
                        ?: throw invalidFields(backendText("backendEntryFieldStyleCollection", "field" to label))
                RecordedEntryField(styleId = styleId, fieldId = id1, value = null, baseStyle = baseStyle)
            }
        }
    }

    private fun requireNoJudgeAssignment(
        competitionId: UUID,
        brewerId: UUID,
        category: JudgingCategory,
        rounds: List<JudgingRound>,
    ) {
        val judgeAssignments = assignments.findAllByEntryCompetitionIdAndJudgeIdOrderByEntryIdAsc(competitionId, brewerId)
        if (judgeAssignments.isEmpty()) return

        val eligibility = JudgingEligibility(entries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds = rounds)
        if (judgeAssignments.any { category in eligibility.categoriesFor(entryId = checkNotNull(it.entry.id), roundId = it.roundId) }) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeAlreadyInCategory"))
        }
    }

    private fun requireBrewer(user: User?): User {
        if (user == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (!user.isMaster() && Role.BREWER !in user.roles) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        return user
    }

    private fun requireOpenRegistration(deadline: LocalDate?) {
        requireOpenRegistration(deadline = deadline, clock = clock)
    }

    private fun requireEntryRegistration(competition: Competition) {
        if (competition.status != CompetitionStatus.REGISTRATION) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntriesUnavailableForStatus"))
        }
    }

    private fun lockCompetition(id: UUID) = competitions.lockById(id) ?: throw notFound()

    private fun ownEntry(
        competitionId: UUID,
        brewerId: UUID,
        entryId: UUID,
    ) = entries.findByIdAndCompetitionIdAndBrewerId(entryId, competitionId, brewerId) ?: throw notFound()

    private fun versionIds(competition: Competition): Set<UUID> = competition.styleVersions.map { checkNotNull(it.id) }.toSet()

    private fun Competition.allowsCategory(
        versionId: UUID,
        categoryNumber: Int,
    ): Boolean {
        val allowed = styleCategories.filter { it.versionId == versionId }
        return allowed.isEmpty() || allowed.any { it.categoryNumber == categoryNumber }
    }

    private fun resolveStyle(
        competition: Competition,
        styleId: UUID,
        lock: Boolean = false,
    ): BeerStyle {
        if (lock) guidelines.lockByStyleId(styleId)
        val style = styles.findStyleById(styleId)
        if (style == null || style.category.version.id !in versionIds(competition) ||
            !competition.allowsCategory(checkNotNull(style.category.version.id), style.category.number)
        ) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendChooseCompetitionStyle"))
        }
        return style
    }

    private fun BeerEntryWrite.measurements(
        type: BeverageType,
        required: Boolean,
    ): EntryMeasurements? {
        val supplied =
            abv != null || ibu != null || ebc != null || brewDate != null ||
                productionDate != null || sweetness != null || carbonation != null
        if (!required && !supplied) return null
        if (type == BeverageType.BEER) {
            if (productionDate != null || sweetness != null || carbonation != null) {
                throw invalidFields(backendText("backendBeerDateOnly"))
            }
            if (abv == null || ibu == null || ebc == null || brewDate == null) {
                throw invalidFields(backendText("backendBeerMeasurementsRequired"))
            }
            return EntryMeasurements(abv = abv, ibu = ibu, ebc = ebc, brewDate = brewDate)
        }
        if (ibu != null || ebc != null || brewDate != null) {
            throw invalidFields(backendText("backendBeerMeasurementsOnly"))
        }
        if (abv == null || productionDate == null || sweetness == null || carbonation == null) {
            throw invalidFields(backendText("backendMeadMeasurementsRequired"))
        }
        return EntryMeasurements(abv = abv, productionDate = productionDate, sweetness = sweetness, carbonation = carbonation)
    }

    private fun invalidFields(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)

    private fun BeerEntry.toDetails() =
        BeerEntryDetails(
            id = checkNotNull(id),
            name = name,
            description = description,
            style = style.toModel(),
            beverageType = beverageType,
            abv = measurements?.abv,
            ibu = measurements?.ibu,
            ebc = measurements?.ebc,
            brewDate = measurements?.brewDate,
            productionDate = measurements?.productionDate,
            sweetness = measurements?.sweetness,
            carbonation = measurements?.carbonation,
            customFields = submittedFields(),
            disqualificationComment = disqualificationComment,
        )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}

fun RegisteredBeerStyle.toModel() =
    BeerEntryStyle(
        styleId = styleId,
        versionId = versionId,
        guidelineName = guidelineName,
        versionLabel = versionLabel,
        categoryNumber = categoryNumber,
        categoryName = categoryName,
        code = code,
        name = name,
    )

fun BeerEntry.submittedFields(): List<EntryFieldValue> {
    val values = fieldValues.associateBy { it.fieldId }
    return catalogStyle.entryFields.mapNotNull { field ->
        (val value, val base = baseStyle) = values[field.id] ?: return@mapNotNull null
        EntryFieldValue(
            field = field.toModel(),
            value = base?.id?.toString() ?: value,
            displayValue =
                base?.let {
                    BaseStyleChoice(
                        id = checkNotNull(it.id),
                        categoryNumber = it.category.number,
                        code = it.code,
                        name = it.name,
                        versionLabel = it.category.version.label,
                    ).displayLabel()
                },
        )
    }
}

fun styleCode(
    categoryNumber: Int,
    code: String,
): String = if (code.matches(bjcpProductCode)) code else "$categoryNumber$code"

internal fun BaseStyleChoice.displayLabel(): String = "${styleCode(categoryNumber, code)} · $name ($versionLabel)"
