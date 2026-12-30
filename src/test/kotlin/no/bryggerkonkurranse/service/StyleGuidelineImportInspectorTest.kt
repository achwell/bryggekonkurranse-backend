package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import jakarta.validation.Validation
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockMultipartFile
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class StyleGuidelineImportInspectorTest {
    @Test
    fun `rejects oversized file before looking up a guideline`() {
        val guidelineId = UUID.randomUUID()
        val guidelines = mockk<StyleGuidelineService>()
        val inspector = inspector(guidelines)
        val file = mockk<MultipartFile> { every { size } returns 12L * 1024 * 1024 + 1 }

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                inspector.inspect(guidelineId, file, null, null)
            }

        assertEquals(HttpStatus.CONTENT_TOO_LARGE, failure.statusCode)
        verify(exactly = 0) { guidelines.getGuideline(any()) }
    }

    @Test
    fun `rejects non year edition before parsing the file`() {
        val guidelines = mockk<StyleGuidelineService>()
        val inspector = inspector(guidelines)
        val file = MockMultipartFile("file", "styles.xml", "application/xml", byteArrayOf(1))

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                inspector.inspect(UUID.randomUUID(), file, null, "2026-edition")
            }

        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, failure.statusCode)
        verify(exactly = 0) { guidelines.getGuideline(any()) }
    }

    @Test
    fun `maps unrecognized file input to unsupported media type`() {
        val guidelineId = UUID.randomUUID()
        val guideline = mockk<StyleGuidelineDetails> { every { beverageType } returns BeverageType.BEER }
        val guidelines = mockk<StyleGuidelineService> { every { getGuideline(guidelineId) } returns guideline }
        val inspector = inspector(guidelines)
        val file = MockMultipartFile("file", "styles.xml", "application/xml", "<broken".toByteArray())

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                inspector.inspect(guidelineId, file, null, null)
            }

        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, failure.statusCode)
    }

    private fun inspector(guidelines: StyleGuidelineService) =
        StyleGuidelineImportInspector(guidelines, Validation.buildDefaultValidatorFactory().validator)
}
