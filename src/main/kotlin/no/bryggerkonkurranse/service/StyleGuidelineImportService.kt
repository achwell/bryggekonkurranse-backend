package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportResolution
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionSummary
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import no.bryggerkonkurranse.service.styleimport.MergedStyleImport
import no.bryggerkonkurranse.service.styleimport.mergeStyleImport
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class StyleGuidelineImportService(
    private val versions: StyleGuidelineVersionService,
    private val versionQueries: StyleGuidelineVersionQueryService,
    private val sources: StyleVersionSourceRepository,
) {
    @Transactional
    fun importVersion(
        guidelineId: UUID,
        body: StyleVersionWrite,
        positionalCodes: Boolean,
        resolution: StyleImportResolution?,
    ): StyleVersionDetails {
        (val merged, val revision) =
            reviewImport(
                guidelineId = guidelineId,
                body = body,
                positionalCodes = positionalCodes,
                choices = resolution?.choices.orEmpty(),
            )
        val conflictKeys = merged.conflicts.map { it.key }.toSet()
        if (resolution?.choices.orEmpty().keys != conflictKeys || (resolution != null && resolution.revision != revision)) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendStyleImportReviewRequired"))
        }
        return versions.saveImportedVersion(guidelineId, merged.version, body)
    }

    internal fun reviewImport(
        guidelineId: UUID,
        body: StyleVersionWrite,
        positionalCodes: Boolean,
        choices: Map<String, StyleImportChoice> = emptyMap(),
    ): StyleGuidelineImportReview {
        val previous = versionQueries.summaries(guidelineId).firstOrNull()
        val stored = previous?.let { versionQueries.getVersion(guidelineId = guidelineId, versionId = it.id) }
        val source = previous?.let { sources.find(it.id) }
        return StyleGuidelineImportReview(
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
            revision = versionQueries.digest(listOf(stored, source, body, positionalCodes)),
            previousSourceAvailable = source != null,
        )
    }
}

internal data class StyleGuidelineImportReview(
    val previous: StyleVersionSummary?,
    val merged: MergedStyleImport,
    val revision: String,
    val previousSourceAvailable: Boolean,
)
