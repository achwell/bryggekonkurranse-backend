package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toSummary
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import no.bryggerkonkurranse.model.StyleGuidelineSummary
import no.bryggerkonkurranse.model.StyleGuidelineWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class StyleGuidelineService(
    private val entries: BeerEntryRepository,
    private val guidelines: StyleGuidelineRepository,
    private val settings: StyleGuidelineSettingsRepository,
    private val versionQueries: StyleGuidelineVersionQueryService,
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
        return StyleGuidelineDetails(
            id = id,
            name = guideline.name,
            beverageType = guideline.beverageType,
            versions = versionQueries.summaries(id),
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

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
