package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.mapper.toSummary
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionSummary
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
class StyleGuidelineVersionQueryService(
    private val versions: StyleGuidelineVersionRepository,
    private val settings: StyleGuidelineSettingsRepository,
    private val sources: StyleVersionSourceRepository,
    private val fingerprint: StyleVersionFingerprint,
) {
    fun summaries(guidelineId: UUID): List<StyleVersionSummary> {
        val defaultVersionId = settings.defaultVersionId(guidelineId)
        val originals = sources.originalVersionIds(guidelineId)
        return versions
            .findAllByGuidelineIdOrderByLabelDesc(guidelineId)
            .map { it.toSummary(defaultVersionId, originals) }
            .sortedByDescending { it.isDefault }
    }

    fun getVersion(
        guidelineId: UUID,
        versionId: UUID,
    ): StyleVersionDetails = (versions.findByGuidelineIdAndId(guidelineId, versionId) ?: throw notFound()).toDetails()

    fun versionLabelExists(
        guidelineId: UUID,
        label: String,
    ): Boolean = versions.existsByGuidelineIdAndLabel(guidelineId, label)

    fun versionTag(version: StyleVersionDetails): String = fingerprint.entityTag(version)

    internal fun digest(value: Any): String = fingerprint.digest(value)

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
