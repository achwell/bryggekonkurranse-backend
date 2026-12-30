package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.model.StyleGuidelineDetails
import no.bryggerkonkurranse.service.StyleGuidelineService
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import java.util.UUID

class StyleGuidelineResourceTest {
    @Test
    fun `guideline lookup delegates to guideline service`() {
        val guidelineId = UUID.randomUUID()
        val details = mockk<StyleGuidelineDetails>()
        val guidelines =
            mockk<StyleGuidelineService> {
                every { getGuideline(guidelineId) } returns details
            }
        val resource = StyleGuidelineResource(guidelines)

        assertSame(details, resource.getStyleGuideline(guidelineId))

        verify { guidelines.getGuideline(guidelineId) }
    }
}
