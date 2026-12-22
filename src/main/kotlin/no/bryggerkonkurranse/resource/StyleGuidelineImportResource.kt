package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.StyleImportPreview
import no.bryggerkonkurranse.model.StyleImportResolution
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.service.StyleGuidelineImportInspector
import no.bryggerkonkurranse.service.StyleGuidelineImportService
import no.bryggerkonkurranse.service.StyleGuidelineVersionQueryService
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import tools.jackson.core.JacksonException
import tools.jackson.databind.ObjectMapper
import java.util.UUID

@RestController
@Tag(name = "Style guideline imports")
@RequestMapping("$STYLE_GUIDELINES_API_PATH/{guidelineId}/versions", version = AUTH_VERSION)
class StyleGuidelineImportResource(
    private val versions: StyleGuidelineVersionQueryService,
    private val imports: StyleGuidelineImportService,
    private val inspector: StyleGuidelineImportInspector,
    private val json: ObjectMapper,
) {
    @PostMapping("/import", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Import and merge a style guideline version")
    @ResponseStatus(HttpStatus.CREATED)
    fun importStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @RequestPart("file") file: MultipartFile,
        @RequestPart("label", required = false) label: String?,
        @RequestPart("edition", required = false) edition: String?,
        @RequestPart("resolutions", required = false) resolutions: String?,
    ): StyleVersionDetails {
        val imported = inspector.inspect(guidelineId = guidelineId, file = file, label = label, edition = edition)
        val choices =
            try {
                resolutions?.let { json.readValue(it, StyleImportResolution::class.java) }
            } catch (_: JacksonException) {
                throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendStyleImportReviewRequired"))
            }
        return imports.importVersion(
            guidelineId = guidelineId,
            body = imported.version,
            positionalCodes = imported.positionalCodes,
            resolution = choices,
        )
    }

    @PostMapping("/import-preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Preview a style guideline version import")
    fun previewStyleGuidelineImport(
        @PathVariable guidelineId: UUID,
        @RequestPart("file") file: MultipartFile,
        @RequestPart("label", required = false) label: String?,
        @RequestPart("edition", required = false) edition: String?,
    ): StyleImportPreview {
        val imported = inspector.inspect(guidelineId = guidelineId, file = file, label = label, edition = edition)
        val (previous, merged, revision, previousSourceAvailable) =
            imports.reviewImport(guidelineId = guidelineId, body = imported.version, positionalCodes = imported.positionalCodes)
        val categories = merged.version.categories
        return StyleImportPreview(
            format = imported.format,
            edition = imported.sourceEdition,
            versionLabel = imported.version.label,
            categoryCount = categories.size,
            styleCount = categories.sumOf { it.styles.size },
            categories = categories,
            versionNameInUse = versions.versionLabelExists(guidelineId = guidelineId, label = imported.version.label),
            previousVersion = previous,
            conflicts = merged.conflicts,
            revision = revision,
            previousSourceAvailable = previousSourceAvailable,
        )
    }

}
