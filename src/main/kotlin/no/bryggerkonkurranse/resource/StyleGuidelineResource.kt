package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.Validator
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import no.bryggerkonkurranse.model.StyleGuidelineSummary
import no.bryggerkonkurranse.model.StyleGuidelineWrite
import no.bryggerkonkurranse.model.StyleImportPreview
import no.bryggerkonkurranse.model.StyleImportResolution
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.service.StyleGuidelineService
import no.bryggerkonkurranse.service.styleimport.StyleImport
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import org.xml.sax.SAXException
import tools.jackson.core.JacksonException
import tools.jackson.databind.ObjectMapper
import java.io.IOException
import java.time.DateTimeException
import java.util.UUID

@RestController
@Tag(name = "Style guidelines")
@RequestMapping(STYLE_GUIDELINES_API_PATH, version = AUTH_VERSION)
class StyleGuidelineResource(
    private val guidelines: StyleGuidelineService,
    private val validator: Validator,
    private val json: ObjectMapper,
) {
    @GetMapping
    @Operation(summary = "List style guidelines")
    fun listStyleGuidelines(): List<StyleGuidelineSummary> = guidelines.listGuidelines()

    @GetMapping("/{guidelineId}")
    @Operation(summary = "Get a style guideline and its versions")
    fun getStyleGuideline(
        @PathVariable guidelineId: UUID,
    ): StyleGuidelineDetails = guidelines.getGuideline(guidelineId)

    @PostMapping
    @Operation(summary = "Create a style guideline")
    @ResponseStatus(HttpStatus.CREATED)
    fun createStyleGuideline(
        @Valid @RequestBody body: StyleGuidelineWrite,
    ): StyleGuidelineSummary = guidelines.createGuideline(body)

    @PutMapping("/{guidelineId}")
    @Operation(summary = "Update a style guideline")
    fun updateStyleGuideline(
        @PathVariable guidelineId: UUID,
        @Valid @RequestBody body: StyleGuidelineWrite,
    ): StyleGuidelineSummary = guidelines.updateGuideline(id = guidelineId, body = body)

    @PutMapping("/{guidelineId}/default")
    @Operation(summary = "Set the default style guideline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setDefaultStyleGuideline(
        @PathVariable guidelineId: UUID,
    ) = guidelines.setDefaultGuideline(guidelineId)

    @DeleteMapping("/{guidelineId}")
    @Operation(summary = "Delete a style guideline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteStyleGuideline(
        @PathVariable guidelineId: UUID,
    ) = guidelines.deleteGuideline(guidelineId)

    @GetMapping("/{guidelineId}/versions/{versionId}")
    @Operation(summary = "Get a style guideline version")
    fun getStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
    ): ResponseEntity<StyleVersionDetails> {
        val version = guidelines.getVersion(guidelineId = guidelineId, versionId = versionId)
        return ResponseEntity.ok().eTag(guidelines.versionTag(version)).body(version)
    }

    @PostMapping("/{guidelineId}/versions")
    @Operation(summary = "Create a style guideline version")
    @ResponseStatus(HttpStatus.CREATED)
    fun createStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @Valid @RequestBody body: StyleVersionWrite,
    ): StyleVersionDetails = guidelines.createVersion(guidelineId = guidelineId, body = body)

    @PostMapping("/{guidelineId}/versions/import", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Import and merge a style guideline version")
    @ResponseStatus(HttpStatus.CREATED)
    fun importStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @RequestPart("file") file: MultipartFile,
        @RequestPart("label", required = false) label: String?,
        @RequestPart("edition", required = false) edition: String?,
        @RequestPart("resolutions", required = false) resolutions: String?,
    ): StyleVersionDetails {
        val imported = inspectImport(guidelineId = guidelineId, file = file, label = label, edition = edition)
        val choices =
            try {
                resolutions?.let { json.readValue(it, StyleImportResolution::class.java) }
            } catch (_: JacksonException) {
                throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendStyleImportReviewRequired"))
            }
        return guidelines.importVersion(
            guidelineId = guidelineId,
            body = imported.version,
            positionalCodes = imported.positionalCodes,
            resolution = choices,
        )
    }

    @PostMapping("/{guidelineId}/versions/import-preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Preview a style guideline version import")
    fun previewStyleGuidelineImport(
        @PathVariable guidelineId: UUID,
        @RequestPart("file") file: MultipartFile,
        @RequestPart("label", required = false) label: String?,
        @RequestPart("edition", required = false) edition: String?,
    ): StyleImportPreview {
        val imported = inspectImport(guidelineId = guidelineId, file = file, label = label, edition = edition)
        (val previous, val merged, val revision, val previousSourceAvailable) =
            guidelines.reviewImport(guidelineId = guidelineId, body = imported.version, positionalCodes = imported.positionalCodes)
        val categories = merged.version.categories
        return StyleImportPreview(
            format = imported.format,
            edition = imported.sourceEdition,
            versionLabel = imported.version.label,
            categoryCount = categories.size,
            styleCount = categories.sumOf { it.styles.size },
            categories = categories,
            versionNameInUse = guidelines.versionLabelExists(guidelineId = guidelineId, label = imported.version.label),
            previousVersion = previous,
            conflicts = merged.conflicts,
            revision = revision,
            previousSourceAvailable = previousSourceAvailable,
        )
    }

    private data class InspectedImport(
        val format: String,
        val sourceEdition: String,
        val version: StyleVersionWrite,
    ) {
        val positionalCodes: Boolean get() = format == "Brewers Association PDF"
    }

    @PutMapping("/{guidelineId}/versions/{versionId}/source", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Upload the source file for a style guideline version")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun uploadStyleGuidelineVersionSource(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
        @RequestPart("file") file: MultipartFile,
        @RequestPart("edition", required = false) edition: String?,
    ) {
        val version = guidelines.getVersion(guidelineId = guidelineId, versionId = versionId)
        val year = version.label.takeIf { Regex("[0-9]{4}").matches(it) }
        val imported =
            inspectImport(
                guidelineId = guidelineId,
                file = file,
                label = null,
                edition = edition,
                defaultBjcpEdition = year,
            )
        guidelines.attachVersionSource(
            guidelineId = guidelineId,
            versionId = versionId,
            source = imported.version,
            positionalCodes = imported.positionalCodes,
        )
    }

    private fun inspectImport(
        guidelineId: UUID,
        file: MultipartFile,
        label: String?,
        edition: String?,
        defaultBjcpEdition: String? = null,
    ): InspectedImport {
        if (file.size > 12L * 1024 * 1024) throw ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE)
        val sourceEdition = edition?.trim()?.ifEmpty { null }
        if (sourceEdition != null && !Regex("[0-9]{4}").matches(sourceEdition)) throw unrecognizedGuidelines()
        val beverageType = guidelines.getGuideline(guidelineId).beverageType
        (val format, val version1 = version) =
            try {
                StyleImport.read(
                    file = file.bytes,
                    beverage = beverageType,
                    edition = sourceEdition,
                    defaultBjcpEdition = defaultBjcpEdition,
                )
            } catch (_: IOException) {
                throw unrecognizedGuidelines()
            } catch (_: SAXException) {
                throw unrecognizedGuidelines()
            } catch (_: IllegalArgumentException) {
                throw unrecognizedGuidelines()
            } catch (_: DateTimeException) {
                throw unrecognizedGuidelines()
            }
        val version = version1.copy(label = label?.trim()?.ifEmpty { null } ?: version1.label)
        if (validator.validate(version).isNotEmpty()) throw unrecognizedGuidelines()
        return InspectedImport(format = format, sourceEdition = version1.label, version = version)
    }

    private fun unrecognizedGuidelines() =
        ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, backendText("backendStyleImportUnrecognized"))

    @PutMapping("/{guidelineId}/versions/{versionId}")
    @Operation(summary = "Update a style guideline version")
    fun updateStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
        @Valid @RequestBody body: StyleVersionWrite,
        @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) ifMatch: String?,
    ): StyleVersionDetails = guidelines.updateVersion(guidelineId = guidelineId, versionId = versionId, body = body, ifMatch = ifMatch)

    @PutMapping("/{guidelineId}/versions/{versionId}/default")
    @Operation(summary = "Set the default style guideline version")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setDefaultStyleVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
    ) = guidelines.setDefaultVersion(guidelineId = guidelineId, versionId = versionId)

    @DeleteMapping("/{guidelineId}/versions/{versionId}")
    @Operation(summary = "Delete a style guideline version")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
    ) = guidelines.deleteVersion(guidelineId = guidelineId, versionId = versionId)
}
