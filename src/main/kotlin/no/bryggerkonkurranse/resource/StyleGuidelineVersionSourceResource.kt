package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.service.StyleGuidelineImportInspector
import no.bryggerkonkurranse.service.StyleGuidelineSourceService
import no.bryggerkonkurranse.service.StyleGuidelineVersionQueryService
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

@RestController
@Tag(name = "Style guideline imports")
@RequestMapping("$STYLE_GUIDELINES_API_PATH/{guidelineId}/versions", version = AUTH_VERSION)
class StyleGuidelineVersionSourceResource(
    private val versions: StyleGuidelineVersionQueryService,
    private val inspector: StyleGuidelineImportInspector,
    private val sources: StyleGuidelineSourceService,
) {
    @PutMapping("/{versionId}/source", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Upload the source file for a style guideline version")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun uploadStyleGuidelineVersionSource(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
        @RequestPart("file") file: MultipartFile,
        @RequestPart("edition", required = false) edition: String?,
    ) {
        val version: StyleVersionDetails = versions.getVersion(guidelineId = guidelineId, versionId = versionId)
        val year = version.label.takeIf { Regex("[0-9]{4}").matches(it) }
        val imported = inspector.inspect(guidelineId = guidelineId, file = file, label = null, edition = edition, defaultBjcpEdition = year)
        sources.attachOriginalSource(
            guidelineId = guidelineId,
            versionId = versionId,
            source = imported.version,
            positionalCodes = imported.positionalCodes,
        )
    }
}
