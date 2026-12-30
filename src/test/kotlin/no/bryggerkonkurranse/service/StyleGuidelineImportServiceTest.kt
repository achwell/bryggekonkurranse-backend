package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportResolution
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class StyleGuidelineImportServiceTest {
    @Test
    fun `saves merged import through shared version persistence`() {
        val guidelineId = UUID.randomUUID()
        val body = StyleVersionWrite(label = "2026", categories = emptyList())
        val saved = mockk<StyleVersionDetails>()
        val versions =
            mockk<StyleGuidelineVersionService> {
                every { saveImportedVersion(guidelineId, body, body) } returns saved
            }
        val queries =
            mockk<StyleGuidelineVersionQueryService> {
                every { summaries(guidelineId) } returns emptyList()
                every { digest(any()) } returns "revision"
            }
        val service = StyleGuidelineImportService(versions, queries, mockk<StyleVersionSourceRepository>())

        assertEquals(saved, service.importVersion(guidelineId, body, positionalCodes = false, resolution = null))

        verify(exactly = 1) { versions.saveImportedVersion(guidelineId, body, body) }
    }

    @Test
    fun `requires review choices to match merged conflicts`() {
        val guidelineId = UUID.randomUUID()
        val body = StyleVersionWrite(label = "2026", categories = emptyList())
        val versions =
            mockk<StyleGuidelineVersionService> {
            }
        val queries =
            mockk<StyleGuidelineVersionQueryService> {
                every { summaries(guidelineId) } returns emptyList()
                every { digest(any()) } returns "revision"
            }
        val service = StyleGuidelineImportService(versions, queries, mockk<StyleVersionSourceRepository>())

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.importVersion(
                    guidelineId,
                    body,
                    positionalCodes = false,
                    resolution = StyleImportResolution("revision", mapOf("stale-conflict" to StyleImportChoice.IMPORT)),
                )
            }

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, failure.statusCode)
        verify(exactly = 0) { versions.saveImportedVersion(any(), any(), any()) }
    }
}
