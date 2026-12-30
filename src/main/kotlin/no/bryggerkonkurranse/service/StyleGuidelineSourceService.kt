package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import no.bryggerkonkurranse.service.styleimport.StyleImportMatcher
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class StyleGuidelineSourceService(
    private val guidelines: StyleGuidelineRepository,
    private val versions: StyleGuidelineVersionRepository,
    private val sources: StyleVersionSourceRepository,
    private val validator: StyleGuidelineVersionValidator,
) {
    @Transactional
    fun attachOriginalSource(
        guidelineId: UUID,
        versionId: UUID,
        source: StyleVersionWrite,
        positionalCodes: Boolean,
    ) {
        if (guidelines.lockById(guidelineId) == null) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val version = versions.findByGuidelineIdAndId(guidelineId, versionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (sources.hasOriginal(versionId)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendStyleSourceAlreadyExists"))
        }
        validator.validate(source)
        if (!StyleImportMatcher
                .hasMatchingStyle(current = version.toDetails().categories, source = source, positionalCodes = positionalCodes)
        ) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendStyleSourceDoesNotMatch"))
        }
        sources.save(versionId = versionId, source = source, originalFile = true)
    }
}
