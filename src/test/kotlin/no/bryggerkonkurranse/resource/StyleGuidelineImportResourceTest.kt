package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import jakarta.validation.Validation
import no.bryggerkonkurranse.configuration.STYLE_GUIDELINES_API_PATH
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.service.StyleGuidelineImportInspector
import no.bryggerkonkurranse.service.StyleGuidelineImportService
import no.bryggerkonkurranse.service.StyleGuidelineService
import no.bryggerkonkurranse.service.StyleGuidelineVersionQueryService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockMultipartFile
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper
import java.util.UUID

class StyleGuidelineImportResourceTest {
    @Test
    fun `XML import is parsed and delegated with requested version label`() {
        val guidelineId = UUID.randomUUID()
        val parsedVersion = slot<StyleVersionWrite>()
        val result = mockk<StyleVersionDetails>()
        val guideline =
            mockk<no.bryggerkonkurranse.model.StyleGuidelineDetails> {
                every { beverageType } returns BeverageType.BEER
            }
        val guidelines =
            mockk<StyleGuidelineService> {
                every { getGuideline(guidelineId) } returns guideline
            }
        val imports =
            mockk<StyleGuidelineImportService> {
                every { importVersion(guidelineId, capture(parsedVersion), false, null) } returns result
            }
        val resource = resource(guidelines = guidelines, imports = imports)
        val file = MockMultipartFile("file", "styles.xml", "application/xml", xml().toByteArray())

        val response = resource.importStyleGuidelineVersion(guidelineId, file, "Custom label", null, null)

        assertSame(result, response)
        assertEquals("Custom label", parsedVersion.captured.label)
        assertEquals(
            "Lager",
            parsedVersion.captured.categories
                .single()
                .name,
        )
        verify { imports.importVersion(guidelineId, any(), false, null) }
    }

    @Test
    fun `oversized import is rejected before parsing or service calls`() {
        val file =
            mockk<org.springframework.web.multipart.MultipartFile> {
                every { size } returns 12L * 1024 * 1024 + 1
            }
        val resource = resource()

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                resource.importStyleGuidelineVersion(UUID.randomUUID(), file, null, null, null)
            }

        assertEquals(HttpStatus.CONTENT_TOO_LARGE, failure.statusCode)
    }

    @Test
    fun `import routes retain their existing version path`() {
        val base =
            StyleGuidelineImportResource::class.java
                .getAnnotation(RequestMapping::class.java)
                .value
                .single()
        val methods = StyleGuidelineImportResource::class.java.declaredMethods.associateBy { it.name }

        assertEquals("$STYLE_GUIDELINES_API_PATH/{guidelineId}/versions", base)
        assertEquals(
            "/import",
            methods
                .getValue("importStyleGuidelineVersion")
                .getAnnotation(PostMapping::class.java)
                .value
                .single(),
        )
        assertEquals(
            "/import-preview",
            methods
                .getValue("previewStyleGuidelineImport")
                .getAnnotation(PostMapping::class.java)
                .value
                .single(),
        )
    }

    private fun resource(
        guidelines: StyleGuidelineService = mockk(),
        versions: StyleGuidelineVersionQueryService = mockk(),
        imports: StyleGuidelineImportService = mockk(),
    ) = StyleGuidelineImportResource(
        versions = versions,
        imports = imports,
        inspector = StyleGuidelineImportInspector(guidelines, Validation.buildDefaultValidatorFactory().validator),
        json = ObjectMapper(),
    )

    private fun xml() =
        """
        <styles xmlns="https://norbrygg.no/typedefinisjoner">
          <version>2026-12-02</version>
          <type><type_number>1</type_number><type_name>Lager</type_name>
            <style><name>Testlager</name><style_letter>A</style_letter></style>
          </type>
        </styles>
        """.trimIndent()
}
