package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.service.InspectedStyleImport
import no.bryggerkonkurranse.service.StyleGuidelineImportInspector
import no.bryggerkonkurranse.service.StyleGuidelineSourceService
import no.bryggerkonkurranse.service.StyleGuidelineVersionQueryService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockMultipartFile
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import java.util.UUID

class StyleGuidelineVersionSourceResourceTest {
    @Test
    fun `source upload uses the existing BJCP version as the default edition`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val version = StyleVersionDetails(versionId, "2025", emptyList())
        val file = MockMultipartFile("file", "styles.pdf", "application/pdf", byteArrayOf(1, 2))
        val source = StyleVersionWrite("2025", emptyList())
        val versions =
            mockk<StyleGuidelineVersionQueryService> {
                every { getVersion(guidelineId, versionId) } returns version
            }
        val inspector =
            mockk<StyleGuidelineImportInspector> {
                every { inspect(guidelineId, file, null, "2025", "2025") } returns
                    InspectedStyleImport("Brewers Association PDF", "2025", source)
            }
        val sources = mockk<StyleGuidelineSourceService>(relaxed = true)
        val resource = StyleGuidelineVersionSourceResource(versions, inspector, sources)

        resource.uploadStyleGuidelineVersionSource(guidelineId, versionId, file, "2025")

        verify(exactly = 1) { inspector.inspect(guidelineId, file, null, "2025", "2025") }
        verify(exactly = 1) { sources.attachOriginalSource(guidelineId, versionId, source, true) }
    }

    @Test
    fun `source upload route stays under its version`() {
        val base =
            StyleGuidelineVersionSourceResource::class.java
                .getAnnotation(RequestMapping::class.java)
                .value
                .single()
        val method =
            StyleGuidelineVersionSourceResource::class.java.getDeclaredMethod(
                "uploadStyleGuidelineVersionSource",
                UUID::class.java,
                UUID::class.java,
                org.springframework.web.multipart.MultipartFile::class.java,
                String::class.java,
            )

        assertEquals("$STYLE_GUIDELINES_API_PATH/{guidelineId}/versions", base)
        assertEquals("/{versionId}/source", method.getAnnotation(PutMapping::class.java).value.single())
    }
}
