package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import no.bryggerkonkurranse.model.StyleGuidelineSummary
import no.bryggerkonkurranse.model.StyleGuidelineWrite
import no.bryggerkonkurranse.service.StyleGuidelineService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Style guidelines")
@RequestMapping(STYLE_GUIDELINES_API_PATH, version = AUTH_VERSION)
class StyleGuidelineResource(
    private val guidelines: StyleGuidelineService,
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


}
