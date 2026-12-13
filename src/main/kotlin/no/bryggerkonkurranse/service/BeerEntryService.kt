package no.bryggerkonkurranse.service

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
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.EntryStyleRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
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
    private val judgingPlan: JudgingPlanRepository,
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
            .filter { competition.allowsCategory(it.versionId, it.categoryNumber) }
    }

    fun fieldOptions(
        competitionId: UUID,
        brewerId: UUID,
        styleId: UUID,
        entryId: UUID?,
    ): EntryFieldOptions {
        requireBrewer(users.findById(brewerId).orElse(null))
        val competition = competitions.findDetailsById(competitionId) ?: throw notFound()
        val entry = entryId?.let { ownEntry(competitionId, brewerId, it) }
        val style = entry?.catalogStyle?.takeIf { it.id == styleId } ?: resolveStyle(competition, styleId)
        val fields = style.entryFields
        val versionId = checkNotNull(style.category.version.id)
        val choices = if (fields.any { it.type == StyleEntryFieldType.BASE_STYLE }) styles.baseStyles(versionId) else emptyList()
        return EntryFieldOptions(fields.map { it.toModel() }, choices)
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
        val rounds = judgingPlan.rounds(competitionId)
        if (rounds.any { it.stage != competition.stages().first() } ||
            (rounds.isNotEmpty() && competition.stages().first() != JudgingStage.PRELIMINARY)
        ) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEntriesClosed"))
        }
        val style = resolveStyle(competition, body.styleId, lock = true)
        requireNoJudgeAssignment(competitionId, brewerId, style.category(), rounds)
        val entry = BeerEntry(competition, brewer, body.name.trim(), body.description?.trim(), style)
        entry.measurements = body.measurements(entry.beverageType, required = true)
        entry.fieldValues.addAll(recordFields(style, body.fieldValues))
        return entries.saveAndFlush(entry).toDetails().also { judgingPlan.syncSites(competitionId) }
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
        val entry = ownEntry(competitionId, brewerId, entryId)
        requireOpenRegistration(competition.registrationDeadline)
        if (entry.catalogStyle.id != body.styleId) {
            if (judgingPlan.entryIsScheduled(entryId)) {
                throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleLockedAfterScheduled"))
            }
            if (competition.stages().first() != JudgingStage.PRELIMINARY && judgingPlan.rounds(competitionId).isNotEmpty()) {
                throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleLockedAfterFinal"))
            }
            val style = resolveStyle(competition, body.styleId, lock = true)
            if (style.category() != entry.catalogStyle.category()) {
                requireNoJudgeAssignment(competitionId, brewerId, style.category(), judgingPlan.rounds(competitionId))
            }
            val recorded = recordFields(style, body.fieldValues)
            if (entry.fieldValues.isNotEmpty()) {
                entry.fieldValues.clear()
                entries.flush()
            }
            entry.fieldValues.addAll(recorded)
            entry.changeStyle(style)
            entry.measurements = body.measurements(entry.beverageType, required = true)
            entries.flush()
            judgingPlan.syncSites(competitionId)
        } else {
            entry.measurements = body.measurements(entry.beverageType, required = false) ?: entry.measurements
            if (body.fieldValues.isNotEmpty() || entry.fieldValues.isEmpty()) {
                guidelines.lockByStyleId(body.styleId)
                val recorded = recordFields(entry.catalogStyle, body.fieldValues)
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
        val entry = ownEntry(competitionId, brewerId, entryId)
        requireOpenRegistration(competition.registrationDeadline)
        entries.delete(entry)
        entries.flush()
        judgingPlan.syncSites(competitionId)
    }

    private fun recordFields(
        style: BeerStyle,
        submitted: Map<UUID, String?>,
    ): List<RecordedEntryField> {
        val styleId = checkNotNull(style.id)
        val fields = style.entryFields
        val values = submitted
        if (!fields.map { it.id }.toSet().containsAll(values.keys)) {
            throw invalidFields(backendText("backendEntryFieldsWrongStyle"))
        }
        val guidelineId = style.category.version.guideline.id
        return fields.map { field ->
            val value = values[field.id]?.trim()?.takeIf { it.isNotEmpty() }
            if (value == null && field.required) throw invalidFields(backendText("backendEntryFieldRequired", "field" to field.label))
            if (value != null && value.length > 4000) throw invalidFields(backendText("backendEntryFieldTooLong", "field" to field.label))
            if (value == null || field.type == StyleEntryFieldType.TEXT) {
                RecordedEntryField(styleId, field.id, value)
            } else {
                val id =
                    runCatching { UUID.fromString(value) }
                        .getOrNull()
                        ?.takeIf { it.toString().equals(value, ignoreCase = true) }
                        ?: throw invalidFields(backendText("backendEntryFieldStyleInvalid", "field" to field.label))
                val baseStyle =
                    styles.findStyleById(id)?.takeIf { it.category.version.guideline.id == guidelineId }
                        ?: throw invalidFields(backendText("backendEntryFieldStyleCollection", "field" to field.label))
                RecordedEntryField(styleId, field.id, null, baseStyle)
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

        val eligibility = JudgingEligibility(entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds)
        if (judgeAssignments.any { category in eligibility.categoriesFor(checkNotNull(it.entry.id), it.roundId) }) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendJudgeAlreadyInCategory"))
        }
    }

    private fun requireBrewer(user: User?): User {
        if (user == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (!user.isMaster() && Role.BREWER !in user.roles) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        return user
    }

    private fun requireOpenRegistration(deadline: LocalDate?) {
        requireOpenRegistration(deadline, clock)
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
            return EntryMeasurements(abv, ibu = ibu, ebc = ebc, brewDate = brewDate)
        }
        if (ibu != null || ebc != null || brewDate != null) {
            throw invalidFields(backendText("backendBeerMeasurementsOnly"))
        }
        if (abv == null || productionDate == null || sweetness == null || carbonation == null) {
            throw invalidFields(backendText("backendMeadMeasurementsRequired"))
        }
        return EntryMeasurements(abv, productionDate = productionDate, sweetness = sweetness, carbonation = carbonation)
    }

    private fun invalidFields(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)

    private fun BeerEntry.toDetails() =
        BeerEntryDetails(
            checkNotNull(id),
            name,
            description,
            style.toModel(),
            beverageType,
            measurements?.abv,
            measurements?.ibu,
            measurements?.ebc,
            measurements?.brewDate,
            measurements?.productionDate,
            measurements?.sweetness,
            measurements?.carbonation,
            submittedFields(),
            disqualificationComment,
        )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}

internal fun RegisteredBeerStyle.toModel() =
    BeerEntryStyle(
        styleId,
        versionId,
        guidelineName,
        versionLabel,
        categoryNumber,
        categoryName,
        code,
        name,
    )

internal fun BeerEntry.submittedFields(): List<EntryFieldValue> {
    val values = fieldValues.associateBy { it.fieldId }
    return catalogStyle.entryFields.mapNotNull { field ->
        val recorded = values[field.id] ?: return@mapNotNull null
        val base = recorded.baseStyle
        EntryFieldValue(
            field.toModel(),
            base?.id?.toString() ?: recorded.value,
            base?.let {
                BaseStyleChoice(checkNotNull(it.id), it.category.number, it.code, it.name, it.category.version.label).displayLabel()
            },
        )
    }
}

internal fun styleCode(
    categoryNumber: Int,
    code: String,
): String = if (code.matches(bjcpProductCode)) code else "$categoryNumber$code"

internal fun BaseStyleChoice.displayLabel(): String = "${styleCode(categoryNumber, code)} · $name ($versionLabel)"
