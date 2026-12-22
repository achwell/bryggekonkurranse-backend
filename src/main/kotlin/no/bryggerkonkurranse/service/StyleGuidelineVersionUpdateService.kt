package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.mapper.toEntity
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class StyleGuidelineVersionUpdateService(
    private val guidelines: StyleGuidelineRepository,
    private val versions: StyleGuidelineVersionRepository,
    private val sources: StyleVersionSourceRepository,
    private val fingerprint: StyleVersionFingerprint,
    private val validator: StyleGuidelineVersionValidator,
) {
    @Transactional
    fun update(
        guidelineId: UUID,
        versionId: UUID,
        body: StyleVersionWrite,
        ifMatch: String?,
    ): StyleVersionDetails {
        val categories = validator.validate(body)
        if (guidelines.lockById(guidelineId) == null) throw notFound()
        val version = versions.findByGuidelineIdAndId(guidelineId, versionId) ?: throw notFound()
        if (ifMatch != null) {
            val tag = fingerprint.entityTag(version.toDetails())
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
        deleteUnusedStyleVersion { versions.flush() }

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

    private fun duplicateVersion() = ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionExists"))

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
