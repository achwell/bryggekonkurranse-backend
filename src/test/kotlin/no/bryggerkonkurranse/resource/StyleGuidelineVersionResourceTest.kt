package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.service.StyleGuidelineImportService
import no.bryggerkonkurranse.service.StyleGuidelineService
import no.bryggerkonkurranse.service.StyleGuidelineVersionService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestMapping
import java.util.UUID

class StyleGuidelineVersionResourceTest {
    @Test
    fun `version creation delegates to version service`() {
        val guidelineId = UUID.randomUUID()
        val body = StyleVersionWrite(label = "2026", categories = emptyList())
        val saved = mockk<StyleVersionDetails>()
        val versions = mockk<StyleGuidelineVersionService> {
            every { createVersion(guidelineId, body) } returns saved
        }
        val resource =
            StyleGuidelineVersionResource(
                guidelines = mockk<StyleGuidelineService>(),
                versions = versions,
                imports = mockk<StyleGuidelineImportService>(),
                validator = mockk(),
                json = mockk(),
            )

        assertEquals(saved, resource.createStyleGuidelineVersion(guidelineId, body))

        verify { versions.createVersion(guidelineId, body) }
    }

    @Test
    fun `version resource preserves version route and etag`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val version = mockk<StyleVersionDetails>()
        val versions = mockk<StyleGuidelineVersionService> {
            every { getVersion(guidelineId, versionId) } returns version
            every { versionTag(version) } returns "\"version-tag\""
        }
        val resource =
            StyleGuidelineVersionResource(
                guidelines = mockk<StyleGuidelineService>(),
                versions = versions,
                imports = mockk<StyleGuidelineImportService>(),
                validator = mockk(),
                json = mockk(),
            )

        val response: ResponseEntity<StyleVersionDetails> = resource.getStyleGuidelineVersion(guidelineId, versionId)

        assertEquals(version, response.body)
        assertEquals("\"version-tag\"", response.headers.eTag)
        assertEquals("$STYLE_GUIDELINES_API_PATH/{guidelineId}/versions", route())
        verify { versions.getVersion(guidelineId, versionId) }
    }

    private fun route(): String =
        StyleGuidelineVersionResource::class.java
            .getAnnotation(RequestMapping::class.java)
            .value
            .single()
}
