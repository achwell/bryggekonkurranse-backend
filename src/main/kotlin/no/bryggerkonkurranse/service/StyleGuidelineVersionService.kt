package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.mapper.toEntity
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class StyleGuidelineVersionService(
    private val guidelines: StyleGuidelineRepository,
    private val versions: StyleGuidelineVersionRepository,
    private val settings: StyleGuidelineSettingsRepository,
    private val sources: StyleVersionSourceRepository,
    private val validator: StyleGuidelineVersionValidator,
) {
    @Transactional
    fun setDefaultVersion(
        guidelineId: UUID,
        versionId: UUID,
    ) {
        lockGuideline(guidelineId)
        findVersion(guidelineId = guidelineId, versionId = versionId)
        settings.setDefaultVersion(guidelineId = guidelineId, versionId = versionId)
    }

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
    fun saveImportedVersion(
        guidelineId: UUID,
        mergedVersion: StyleVersionWrite,
        originalSource: StyleVersionWrite,
    ): StyleVersionDetails {
        val guideline = lockGuideline(guidelineId)
        val saved = saveNewVersion(guideline = guideline, body = mergedVersion)
        sources.save(versionId = saved.id, source = originalSource, originalFile = true)
        return saved
    }

    private fun saveNewVersion(
        guideline: StyleGuideline,
        body: StyleVersionWrite,
    ): StyleVersionDetails {
        val categories = validator.validate(body)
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
    fun deleteVersion(
        guidelineId: UUID,
        versionId: UUID,
    ) {
        lockGuideline(guidelineId)
        val version = findVersion(guidelineId = guidelineId, versionId = versionId)
        deleteUnusedStyleVersion {
            versions.delete(version)
            versions.flush()
        }
    }

    private fun lockGuideline(id: UUID): StyleGuideline = guidelines.lockById(id) ?: throw notFound()

    private fun findVersion(
        guidelineId: UUID,
        versionId: UUID,
    ): StyleGuidelineVersion = versions.findByGuidelineIdAndId(guidelineId, versionId) ?: throw notFound()

    private fun duplicateVersion() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionExists"))

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)

}
