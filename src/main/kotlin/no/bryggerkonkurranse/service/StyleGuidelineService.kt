package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import no.bryggerkonkurranse.model.StyleGuidelineSummary
import no.bryggerkonkurranse.model.StyleGuidelineWrite
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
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
        return StyleGuidelineDetails(
            id, guideline.name, guideline.beverageType,
            versions.findAllByGuidelineIdOrderByLabelDesc(id)
                .map { it.toSummary(defaultVersionId) }.sortedByDescending { it.isDefault },
            id == settings.defaultGuidelineId(),
        )
    }

    @Transactional
    fun createGuideline(body: StyleGuidelineWrite): StyleGuidelineSummary =
        saveGuideline(StyleGuideline(body.name.trim(), body.beverageType ?: BeverageType.BEER))

    @Transactional
    fun updateGuideline(id: UUID, body: StyleGuidelineWrite): StyleGuidelineSummary {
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
    fun setDefaultVersion(guidelineId: UUID, versionId: UUID) {
        lockGuideline(guidelineId)
        findVersion(guidelineId, versionId)
        settings.setDefaultVersion(guidelineId, versionId)
    }

    fun getVersion(guidelineId: UUID, versionId: UUID): StyleVersionDetails =
        findVersion(guidelineId, versionId).toDetails()

    fun versionTag(version: StyleVersionDetails): String {
        val bytes = json.writeValueAsBytes(version)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return '"' + HexFormat.of().formatHex(digest) + '"'
    }

    @Transactional
    fun createVersion(guidelineId: UUID, body: StyleVersionWrite): StyleVersionDetails {
        val categories = validateCategories(body)
        val guideline = lockGuideline(guidelineId)
        val label = body.label.trim()
        if (versions.existsByGuidelineIdAndLabel(guidelineId, label)) throw duplicateVersion()
        val version = StyleGuidelineVersion(guideline, label)
        version.categories.addAll(categories.map { it.toEntity(version) })
        return versions.saveAndFlush(version).toDetails()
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
        val version = findVersion(guidelineId, versionId)
        if (ifMatch != null) {
            val tag = versionTag(version.toDetails())
            if (ifMatch.split(',').none { it.trim() == tag || it.trim() == "*" }) {
                throw ResponseStatusException(HttpStatus.PRECONDITION_FAILED, backendText("backendVersionChanged"))
            }
        }
        val label = body.label.trim()
        if (versions.existsByGuidelineIdAndLabelAndIdNot(guidelineId, label, versionId)) throw duplicateVersion()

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
                category.styles.addAll(data.styles.filterNotNull().map { it.toEntity(category) })
            }
        }
        versions.flush()
        return version.toDetails()
    }

    @Transactional
    fun deleteVersion(guidelineId: UUID, versionId: UUID) {
        lockGuideline(guidelineId)
        val version = findVersion(guidelineId, versionId)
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

    private fun findVersion(guidelineId: UUID, versionId: UUID): StyleGuidelineVersion =
        versions.findByGuidelineIdAndId(guidelineId, versionId) ?: throw notFound()

    private fun validateCategories(body: StyleVersionWrite): List<StyleCategoryData> {
        val categories = body.categories.map { it ?: throw invalid(backendText("backendCategoryMissing")) }
        if (categories.distinctBy { it.number }.size != categories.size) {
            throw invalid(backendText("backendCategoryNumbersUnique"))
        }
        for ((number, _, styles1) in categories) {
            val styles = styles1.map { it ?: throw invalid(backendText("backendStyleMissing")) }
            if (styles.distinctBy { it.code }.size != styles.size) {
                throw invalid(backendText("backendStyleCodesUnique"))
            }
            for (style in styles) {
                val entryFields = style.entryFields.map { it ?: throw invalid(backendText("backendEntryFieldMissing")) }
                if (entryFields.distinctBy { it.id }.size != entryFields.size) {
                    throw invalid(backendText("backendEntryFieldIdsUnique"))
                }
                if (style.vitals?.hasReversedRange() == true) {
                    throw invalid(backendText("backendStyleRangeInvalid", "style" to "$number${style.code}"))
                }
            }
        }
        return categories
    }

    private fun StyleVitalsData.hasReversedRange(): Boolean =
        listOf(ogMin to ogMax, fgMin to fgMax, abvMin to abvMax, ibuMin to ibuMax, ebcMin to ebcMax)
            .any { (min, max) -> min != null && max != null && min > max }

    private fun duplicateVersion() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionExists"))
    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
    private fun invalid(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)
}
