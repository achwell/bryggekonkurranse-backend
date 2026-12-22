package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.service.StyleGuidelineVersionService
import no.bryggerkonkurranse.service.StyleGuidelineVersionQueryService
import no.bryggerkonkurranse.service.StyleGuidelineVersionUpdateService
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Style guideline versions")
@RequestMapping("$STYLE_GUIDELINES_API_PATH/{guidelineId}/versions", version = AUTH_VERSION)
class StyleGuidelineVersionResource(
    private val versions: StyleGuidelineVersionService,
    private val queries: StyleGuidelineVersionQueryService,
    private val updates: StyleGuidelineVersionUpdateService,
) {
    @GetMapping("/{versionId}")
    @Operation(summary = "Get a style guideline version")
    fun getStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
    ): ResponseEntity<StyleVersionDetails> {
        val version = queries.getVersion(guidelineId = guidelineId, versionId = versionId)
        return ResponseEntity.ok().eTag(queries.versionTag(version)).body(version)
    }

    @PostMapping
    @Operation(summary = "Create a style guideline version")
    @ResponseStatus(HttpStatus.CREATED)
    fun createStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @Valid @RequestBody body: StyleVersionWrite,
    ): StyleVersionDetails = versions.createVersion(guidelineId = guidelineId, body = body)

    @PutMapping("/{versionId}")
    @Operation(summary = "Update a style guideline version")
    fun updateStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
        @Valid @RequestBody body: StyleVersionWrite,
        @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) ifMatch: String?,
    ): StyleVersionDetails = updates.update(guidelineId = guidelineId, versionId = versionId, body = body, ifMatch = ifMatch)

    @PutMapping("/{versionId}/default")
    @Operation(summary = "Set the default style guideline version")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setDefaultStyleVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
    ) = versions.setDefaultVersion(guidelineId = guidelineId, versionId = versionId)

    @DeleteMapping("/{versionId}")
    @Operation(summary = "Delete a style guideline version")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
    ) = versions.deleteVersion(guidelineId = guidelineId, versionId = versionId)
}
