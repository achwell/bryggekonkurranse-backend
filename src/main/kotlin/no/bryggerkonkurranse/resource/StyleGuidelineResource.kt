package no.bryggerkonkurranse.resource

import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import no.bryggerkonkurranse.model.StyleGuidelineSummary
import no.bryggerkonkurranse.model.StyleGuidelineWrite
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.service.StyleGuidelineService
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
@RequestMapping(STYLE_GUIDELINES_API_PATH, version = AUTH_VERSION)
class StyleGuidelineResource(private val guidelines: StyleGuidelineService) {
    @GetMapping
    fun listStyleGuidelines(): List<StyleGuidelineSummary> = guidelines.listGuidelines()

    @GetMapping("/{guidelineId}")
    fun getStyleGuideline(@PathVariable guidelineId: UUID): StyleGuidelineDetails =
        guidelines.getGuideline(guidelineId)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createStyleGuideline(@Valid @RequestBody body: StyleGuidelineWrite): StyleGuidelineSummary =
        guidelines.createGuideline(body)

    @PutMapping("/{guidelineId}")
    fun updateStyleGuideline(
        @PathVariable guidelineId: UUID,
        @Valid @RequestBody body: StyleGuidelineWrite,
    ): StyleGuidelineSummary = guidelines.updateGuideline(guidelineId, body)

    @PutMapping("/{guidelineId}/default")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setDefaultStyleGuideline(@PathVariable guidelineId: UUID) = guidelines.setDefaultGuideline(guidelineId)

    @DeleteMapping("/{guidelineId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteStyleGuideline(@PathVariable guidelineId: UUID) = guidelines.deleteGuideline(guidelineId)

    @GetMapping("/{guidelineId}/versions/{versionId}")
    fun getStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
    ): ResponseEntity<StyleVersionDetails> {
        val version = guidelines.getVersion(guidelineId, versionId)
        return ResponseEntity.ok().eTag(guidelines.versionTag(version)).body(version)
    }

    @PostMapping("/{guidelineId}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    fun createStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @Valid @RequestBody body: StyleVersionWrite,
    ): StyleVersionDetails = guidelines.createVersion(guidelineId, body)

    @PutMapping("/{guidelineId}/versions/{versionId}")
    fun updateStyleGuidelineVersion(
        @PathVariable guidelineId: UUID,
        @PathVariable versionId: UUID,
        @Valid @RequestBody body: StyleVersionWrite,
        @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) ifMatch: String?,
    ): StyleVersionDetails = guidelines.updateVersion(guidelineId, versionId, body, ifMatch)

    @PutMapping("/{guidelineId}/versions/{versionId}/default")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setDefaultStyleVersion(@PathVariable guidelineId: UUID, @PathVariable versionId: UUID) =
        guidelines.setDefaultVersion(guidelineId, versionId)

    @DeleteMapping("/{guidelineId}/versions/{versionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteStyleGuidelineVersion(@PathVariable guidelineId: UUID, @PathVariable versionId: UUID) =
        guidelines.deleteVersion(guidelineId, versionId)
}
