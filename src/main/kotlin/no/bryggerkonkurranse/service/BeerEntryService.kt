package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.EntryMeasurements
import no.bryggerkonkurranse.entity.RecordedEntryField
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.entity.StyleFieldDefinition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.BaseStyleChoice
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryStyle
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.BeverageType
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
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

private val bjcpProductCode = Regex("[MC]\\d+[A-Z]")

@Service
@Transactional(readOnly = true)
class BeerEntryService(
    private val entries: BeerEntryRepository,
    private val competitions: CompetitionRepository,
    private val users: UserRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val styles: EntryStyleRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val assignments: JudgingAssignmentRepository,
) {
    fun list(competitionId: UUID, brewerId: UUID): List<BeerEntryDetails> {
        requireBrewer(users.findById(brewerId).orElse(null))
        if (!competitions.existsById(competitionId)) throw notFound()
        return entries.findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(competitionId, brewerId)
            .map { it.toDetails() }
    }

    fun listStyles(competitionId: UUID, brewerId: UUID): List<EntryStyleOption> {
        requireBrewer(users.findById(brewerId).orElse(null))
        val competition = competitions.findDetailsById(competitionId) ?: throw notFound()
        val versions = versionIds(competition)
        return if (versions.isEmpty()) emptyList() else styles.listForVersions(versions, guidelineSettings.defaultGuidelineId())
    }

    fun fieldOptions(competitionId: UUID, brewerId: UUID, styleId: UUID, entryId: UUID?): EntryFieldOptions {
        requireBrewer(users.findById(brewerId).orElse(null))
        val competition = competitions.findDetailsById(competitionId) ?: throw notFound()
        val entry = entryId?.let { ownEntry(competitionId, brewerId, it) }
        val (fields, versionId) = if (entry != null && entry.style.styleId == styleId) {
            existingFields(entry) to entry.style.versionId
        } else {
            val option = resolveStyle(competition, styleId)
            activeFields(styleId) to option.versionId
        }
        val choices = if (fields.any { it.type == StyleEntryFieldType.BASE_STYLE }) styles.baseStyles(versionId) else emptyList()
        return EntryFieldOptions(fields.map { it.toModel() }, choices)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun create(competitionId: UUID, brewerId: UUID, body: BeerEntryWrite): BeerEntryDetails {
        val brewer = requireBrewer(users.lockById(brewerId))
        val competition = lockCompetition(competitionId)
        val rounds = judgingPlan.rounds(competitionId)
        if (rounds.any { it.stage != competition.stages().first() } ||
            (rounds.isNotEmpty() && competition.stages().first() != JudgingStage.PRELIMINARY)
        ) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Påmeldingen er stengt fordi finalene har startet.")
        }
        val option = resolveStyle(competition, body.styleId)
        val style = option.toRegisteredStyle()
        requireNoJudgeAssignment(competitionId, brewerId, style.category(), rounds)
        val entry = BeerEntry(
            competition, brewer, body.name.trim(), body.description?.trim(),
            style, option.beverageType, body.measurements(option.beverageType, required = true),
        )
        entry.fieldValues.addAll(recordFields(activeFields(body.styleId), style.versionId, body.fieldValues))
        return entries.saveAndFlush(entry).toDetails().also { judgingPlan.syncSites(competitionId) }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun update(competitionId: UUID, brewerId: UUID, entryId: UUID, body: BeerEntryWrite): BeerEntryDetails {
        requireBrewer(users.lockById(brewerId))
        val competition = lockCompetition(competitionId)
        val entry = ownEntry(competitionId, brewerId, entryId)
        if (entry.style.styleId != body.styleId) {
            if (judgingPlan.entryIsScheduled(entryId)) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "Stilen kan ikke endres etter at bidraget er satt opp i en runde.")
            }
            if (competition.stages().first() != JudgingStage.PRELIMINARY && judgingPlan.rounds(competitionId).isNotEmpty()) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "Stilen kan ikke endres etter at finalen har startet.")
            }
            val option = resolveStyle(competition, body.styleId)
            val style = option.toRegisteredStyle()
            if (style.category() != entry.style.category()) {
                requireNoJudgeAssignment(competitionId, brewerId, style.category(), judgingPlan.rounds(competitionId))
            }
            val recorded = recordFields(activeFields(body.styleId), style.versionId, body.fieldValues)
            if (entry.fieldValues.isNotEmpty()) {
                entry.fieldValues.clear()
                entries.flush()
            }
            entry.fieldValues.addAll(recorded)
            entry.style = style
            entry.beverageType = option.beverageType
            entry.measurements = body.measurements(option.beverageType, required = true)
            entries.flush()
            judgingPlan.syncSites(competitionId)
        } else {
            entry.measurements = body.measurements(entry.beverageType, required = false) ?: entry.measurements
            if (body.fieldValues != null || entry.fieldValues.isEmpty()) {
                val recorded = recordFields(existingFields(entry), entry.style.versionId, body.fieldValues, entry.fieldValues)
                entry.fieldValues.clear()
                entry.fieldValues.addAll(recorded)
            }
        }
        entry.name = body.name.trim()
        entry.description = body.description?.trim()
        return entry.toDetails()
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun delete(competitionId: UUID, brewerId: UUID, entryId: UUID) {
        requireBrewer(users.lockById(brewerId))
        lockCompetition(competitionId)
        entries.delete(ownEntry(competitionId, brewerId, entryId))
        entries.flush()
        judgingPlan.syncSites(competitionId)
    }

    private fun activeFields(styleId: UUID) = (styles.findStyleById(styleId) ?: throw notFound()).entryFields

    private fun existingFields(entry: BeerEntry): List<StyleFieldDefinition> =
        if (entry.fieldValues.isNotEmpty()) entry.fieldValues.map { it.field }
        else styles.findStyleById(entry.style.styleId)?.entryFields.orEmpty()

    private fun recordFields(
        fields: List<StyleFieldDefinition>,
        versionId: UUID,
        submitted: Map<UUID, String?>?,
        previous: List<RecordedEntryField> = emptyList(),
    ): List<RecordedEntryField> {
        val values = submitted.orEmpty()
        if (!fields.map { it.id }.toSet().containsAll(values.keys)) {
            throw invalidFields("Påmeldingen inneholder felt som ikke hører til stilen.")
        }
        val choices by lazy { styles.baseStyles(versionId).associateBy { it.id } }
        val previousById = previous.associateBy { it.field.id }
        return fields.map { field ->
            val value = values[field.id]?.trim()?.takeIf { it.isNotEmpty() }
            if (value == null && field.required) throw invalidFields("Fyll ut «${field.label}».")
            if (value != null && value.length > 4000) throw invalidFields("«${field.label}» kan ha maks 4000 tegn.")
            if (value == null || field.type == StyleEntryFieldType.TEXT) {
                RecordedEntryField(field, value)
            } else {
                val id = runCatching { UUID.fromString(value) }.getOrNull()
                    ?.takeIf { it.toString().equals(value, ignoreCase = true) }
                    ?: throw invalidFields("Velg en gyldig stil for «${field.label}».")
                val savedLabel = previousById[field.id]?.takeIf { it.value == id.toString() }?.displayValue
                val label = savedLabel ?: choices[id]?.displayLabel()
                ?: throw invalidFields("Velg en stil fra samme typedefinisjonssamling for «${field.label}».")
                RecordedEntryField(field, id.toString(), label)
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
            throw ResponseStatusException(HttpStatus.CONFLICT, "Du har allerede et dommeroppdrag i denne kategorien.")
        }
    }

    private fun requireBrewer(user: User?): User {
        if (user == null) throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (Role.BREWER !in user.roles) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        return user
    }

    private fun lockCompetition(id: UUID) = competitions.lockById(id) ?: throw notFound()

    private fun ownEntry(competitionId: UUID, brewerId: UUID, entryId: UUID) =
        entries.findByIdAndCompetitionIdAndBrewerId(entryId, competitionId, brewerId) ?: throw notFound()

    private fun versionIds(competition: Competition): Set<UUID> =
        competition.styleVersions.map { checkNotNull(it.id) }.toSet()

    private fun resolveStyle(competition: Competition, styleId: UUID): EntryStyleOption {
        val versions = versionIds(competition)
        val option = if (versions.isEmpty()) null else styles.findForVersions(styleId, versions)
        return option ?: throw ResponseStatusException(
            HttpStatus.UNPROCESSABLE_CONTENT, "Velg en stil fra konkurransens typedefinisjoner.",
        )
    }

    private fun BeerEntryWrite.measurements(type: BeverageType, required: Boolean): EntryMeasurements? {
        val supplied = abv != null || ibu != null || ebc != null || brewDate != null ||
                productionDate != null || sweetness != null || carbonation != null
        if (!required && !supplied) return null
        if (type == BeverageType.BEER) {
            if (productionDate != null || sweetness != null || carbonation != null) {
                throw invalidFields("Bruk bryggedato for øl. Produksjonsdato, sødme og karbonering gjelder mjød og sider.")
            }
            if (abv == null || ibu == null || ebc == null || brewDate == null) {
                throw invalidFields("Fyll ut ABV, IBU, EBC og bryggedato for øl.")
            }
            return EntryMeasurements(abv, ibu = ibu, ebc = ebc, brewDate = brewDate)
        }
        if (ibu != null || ebc != null || brewDate != null) {
            throw invalidFields("IBU, EBC og bryggedato gjelder bare øl.")
        }
        if (abv == null || productionDate == null || sweetness == null || carbonation == null) {
            throw invalidFields("Fyll ut ABV, produksjonsdato, sødme og karbonering for mjød og sider.")
        }
        return EntryMeasurements(abv, productionDate = productionDate, sweetness = sweetness, carbonation = carbonation)
    }

    private fun invalidFields(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)

    private fun EntryStyleOption.toRegisteredStyle() = RegisteredBeerStyle(
        styleId, versionId, guidelineName, versionLabel, categoryNumber, categoryName, code, name,
    )

    private fun BeerEntry.toDetails() = BeerEntryDetails(
        checkNotNull(id), name, description, style.toModel(), beverageType,
        measurements?.abv, measurements?.ibu, measurements?.ebc, measurements?.brewDate,
        measurements?.productionDate, measurements?.sweetness, measurements?.carbonation,
        submittedFields(), disqualificationComment,
    )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}

internal fun RegisteredBeerStyle.toModel() = BeerEntryStyle(
    styleId, versionId, guidelineName, versionLabel, categoryNumber, categoryName, code, name,
)

internal fun BeerEntry.submittedFields(): List<EntryFieldValue> =
    fieldValues.map { EntryFieldValue(it.field.toModel(), it.value, it.displayValue) }


internal fun styleCode(categoryNumber: Int, code: String): String =
    if (code.matches(bjcpProductCode)) code else "$categoryNumber$code"

internal fun BaseStyleChoice.displayLabel(): String = "${styleCode(categoryNumber, code)} · $name ($versionLabel)"
