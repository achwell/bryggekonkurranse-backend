package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toEntity

import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.mapper.toSummary

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import no.bryggerkonkurranse.model.StyleGuidelineSummary
import no.bryggerkonkurranse.model.StyleGuidelineWrite
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportResolution
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionSummary
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import no.bryggerkonkurranse.service.styleimport.MergedStyleImport
import no.bryggerkonkurranse.service.styleimport.hasMatchingStyle
import no.bryggerkonkurranse.service.styleimport.mergeStyleImport
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID

@Service
@Transactional(readOnly = true)
class StyleGuidelineService(
    private val entries: BeerEntryRepository,
    private val guidelines: StyleGuidelineRepository,
    private val versions: StyleGuidelineVersionRepository,
    private val settings: StyleGuidelineSettingsRepository,
    private val sources: StyleVersionSourceRepository,
    private val json: ObjectMapper,
) {
    fun listGuidelines(): List<StyleGuidelineSummary> {
        val defaultId = settings.defaultGuidelineId()
        return guidelines.findAllByOrderByNameAsc().map { it.toSummary(defaultId) }.sortedByDescending { it.isDefault }
    }

    @Transactional
    fun setDefaultGuideline(id: UUID) {
        lockGuideline(id)
        settings.setDefaultGuideline(id)
    }

    fun getGuideline(id: UUID): StyleGuidelineDetails {
        val guideline = guidelines.findById(id).orElseThrow { notFound() }
        val defaultVersionId = settings.defaultVersionId(id)
        val originals = sources.originalVersionIds(id)
        return StyleGuidelineDetails(
            id = id,
            name = guideline.name,
            beverageType = guideline.beverageType,
            versions =
                versions
                    .findAllByGuidelineIdOrderByLabelDesc(id)
                    .map { it.toSummary(defaultVersionId, originals) }
                    .sortedByDescending { it.isDefault },
            isDefault = id == settings.defaultGuidelineId(),
        )
    }

    @Transactional
    fun createGuideline(body: StyleGuidelineWrite): StyleGuidelineSummary =
        saveGuideline(StyleGuideline(name = body.name.trim(), beverageType = body.beverageType ?: BeverageType.BEER))

    @Transactional
    fun updateGuideline(
        id: UUID,
        body: StyleGuidelineWrite,
    ): StyleGuidelineSummary {
        val guideline = lockGuideline(id)
        val name = body.name.trim()
        val beverageType = body.beverageType ?: guideline.beverageType
        if ((name != guideline.name || beverageType != guideline.beverageType) && entries.existsByStyleVersionGuidelineId(id)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByCompetition"))
        }
        guideline.name = name
        guideline.beverageType = beverageType
        return saveGuideline(guideline)
    }

    @Transactional
    fun deleteGuideline(id: UUID) {
        val guideline = lockGuideline(id)
        deleteUnused {
            guidelines.delete(guideline)
            guidelines.flush()
        }
    }

    @Transactional
    fun setDefaultVersion(
        guidelineId: UUID,
        versionId: UUID,
    ) {
        lockGuideline(guidelineId)
        findVersion(guidelineId = guidelineId, versionId = versionId)
        settings.setDefaultVersion(guidelineId = guidelineId, versionId = versionId)
    }

    fun getVersion(
        guidelineId: UUID,
        versionId: UUID,
    ): StyleVersionDetails = findVersion(guidelineId = guidelineId, versionId = versionId).toDetails()

    fun versionLabelExists(
        guidelineId: UUID,
        label: String,
    ): Boolean = versions.existsByGuidelineIdAndLabel(guidelineId, label)

    @Transactional
    fun attachVersionSource(
        guidelineId: UUID,
        versionId: UUID,
        source: StyleVersionWrite,
        positionalCodes: Boolean,
    ) {
        lockGuideline(guidelineId)
        val version = getVersion(guidelineId = guidelineId, versionId = versionId)
        if (sources.hasOriginal(versionId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleSourceAlreadyExists"))
        }
        validateCategories(source)
        if (!hasMatchingStyle(current = version.categories, source = source, positionalCodes = positionalCodes)) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendStyleSourceDoesNotMatch"))
        }
        sources.save(versionId = versionId, source = source, originalFile = true)
    }

    fun versionTag(version: StyleVersionDetails): String = "\"${digest(version)}\""

    private fun digest(value: Any): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(value)))

    @Transactional
    fun createVersion(
        guidelineId: UUID,
        body: StyleVersionWrite,
    ): StyleVersionDetails {
        val guideline = lockGuideline(guidelineId)
        val saved = saveNewVersion(guideline, body)
        sources.save(
            versionId = saved.id,
            source = StyleVersionWrite(label = saved.label, categories = saved.categories),
            originalFile = false,
        )
        return saved
    }

    @Transactional
    fun importVersion(
        guidelineId: UUID,
        body: StyleVersionWrite,
        positionalCodes: Boolean,
        resolution: StyleImportResolution?,
    ): StyleVersionDetails {
        val guideline = lockGuideline(guidelineId)
        (val merged, val revision) =
            reviewImport(
                guidelineId = guidelineId,
                body = body,
                positionalCodes = positionalCodes,
                choices = resolution?.choices.orEmpty(),
            )
        val conflictKeys =
            merged.conflicts
                .map { it.key }
                .toSet()
        if (resolution?.choices.orEmpty().keys != conflictKeys || (resolution != null && resolution.revision != revision)) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendStyleImportReviewRequired"))
        }
        val saved = saveNewVersion(guideline = guideline, body = merged.version)
        sources.save(versionId = saved.id, source = body, originalFile = true)
        return saved
    }

    internal data class ImportReview(
        val previous: StyleVersionSummary?,
        val merged: MergedStyleImport,
        val revision: String,
        val previousSourceAvailable: Boolean,
    )

    internal fun reviewImport(
        guidelineId: UUID,
        body: StyleVersionWrite,
        positionalCodes: Boolean,
        choices: Map<String, StyleImportChoice> = emptyMap(),
    ): ImportReview {
        val previous = getGuideline(guidelineId).versions.firstOrNull()
        val stored = previous?.let { getVersion(guidelineId = guidelineId, versionId = it.id) }
        val source = previous?.let { sources.find(it.id) }
        return ImportReview(
            previous = previous,
            merged =
                mergeStyleImport(
                    incoming = body,
                    previous = stored?.categories.orEmpty(),
                    source = source?.stored,
                    positionalCodes = positionalCodes,
                    choices = choices,
                    importSource = source?.imported,
                ),
            revision = digest(listOf(stored, source, body, positionalCodes)),
            previousSourceAvailable = source != null,
        )
    }

    private fun saveNewVersion(
        guideline: StyleGuideline,
        body: StyleVersionWrite,
    ): StyleVersionDetails {
        val categories = validateCategories(body)
        val guidelineId = checkNotNull(guideline.id)
        val label = body.label.trim()
        if (versions.existsByGuidelineIdAndLabel(guidelineId, label)) throw duplicateVersion()
        val version = StyleGuidelineVersion(guideline = guideline, label = label)
        version.categories.addAll(categories.map { it.toEntity(version) })
        val saved = versions.saveAndFlush(version).toDetails()
        settings.setDefaultVersion(guidelineId = guidelineId, versionId = saved.id)
        return saved
    }

    @Transactional
    fun updateVersion(
        guidelineId: UUID,
        versionId: UUID,
        body: StyleVersionWrite,
        ifMatch: String?,
    ): StyleVersionDetails {
        val categories = validateCategories(body)
        lockGuideline(guidelineId)
        val version = findVersion(guidelineId = guidelineId, versionId = versionId)
        if (ifMatch != null) {
            val tag = versionTag(version.toDetails())
            if (ifMatch.split(',').none { it.trim() == tag || it.trim() == "*" }) {
                throw ResponseStatusException(HttpStatus.PRECONDITION_FAILED, backendText("backendVersionChanged"))
            }
        }
        val label = body.label.trim()
        if (versions.existsByGuidelineIdAndLabelAndIdNot(guidelineId, label, versionId)) throw duplicateVersion()

        if (sources.find(versionId) == null) {
            (val label1 = label, val categories1 = categories) = version.toDetails()
            sources.save(
                versionId = versionId,
                source = StyleVersionWrite(label = label1, categories = categories1),
                originalFile = false,
            )
        }

        val existingCategories = version.categories.associateBy { it.number }
        val requestedNumbers = categories.map { it.number }.toSet()
        version.categories.removeIf { it.number !in requestedNumbers }
        version.categories.forEach { it.styles.clear() }
        // Keep category references and delete old styles before reusing their codes.
        deleteUnused { versions.flush() }

        version.label = label
        categories.forEach { data ->
            val category = existingCategories[data.number]
            if (category == null) {
                version.categories.add(data.toEntity(version))
            } else {
                category.name = data.name.trim()
                category.styles.addAll(data.styles.map { it.toEntity(category) })
            }
        }
        versions.flush()
        return version.toDetails()
    }

    @Transactional
    fun deleteVersion(
        guidelineId: UUID,
        versionId: UUID,
    ) {
        lockGuideline(guidelineId)
        val version = findVersion(guidelineId = guidelineId, versionId = versionId)
        deleteUnused {
            versions.delete(version)
            versions.flush()
        }
    }

    private fun deleteUnused(delete: () -> Unit) {
        try {
            delete()
        } catch (exception: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByCompetition"), exception)
        }
    }

    private fun saveGuideline(guideline: StyleGuideline): StyleGuidelineSummary =
        try {
            guidelines.saveAndFlush(guideline).toSummary(settings.defaultGuidelineId())
        } catch (exception: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendNameInUse"), exception)
        }

    private fun lockGuideline(id: UUID): StyleGuideline = guidelines.lockById(id) ?: throw notFound()

    private fun findVersion(
        guidelineId: UUID,
        versionId: UUID,
    ): StyleGuidelineVersion = versions.findByGuidelineIdAndId(guidelineId, versionId) ?: throw notFound()

    private fun validateCategories(body: StyleVersionWrite): List<StyleCategoryData> {
        val categories = body.categories
        if (categories.distinctBy { it.number }.size != categories.size) {
            throw invalid(backendText("backendCategoryNumbersUnique"))
        }
        categories.forEach { (val number, val styles) ->
            if (styles.distinctBy { it.code }.size != styles.size) {
                throw invalid(backendText("backendStyleCodesUnique"))
            }
            styles.forEach { (val code, val vitals, val entryFields) ->
                if (entryFields.distinctBy { it.id }.size != entryFields.size) {
                    throw invalid(backendText("backendEntryFieldIdsUnique"))
                }
                if (vitals?.hasReversedRange() == true) {
                    throw invalid(backendText("backendStyleRangeInvalid", "style" to "$number$code"))
                }
            }
        }
        return categories
    }

    private fun StyleVitalsData.hasReversedRange(): Boolean =
        listOf(ogMin to ogMax, fgMin to fgMax, abvMin to abvMax, ibuMin to ibuMax, ebcMin to ebcMax)
            .any { [min, max] -> min != null && max != null && min > max }

    private fun duplicateVersion() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionExists"))

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)
}
