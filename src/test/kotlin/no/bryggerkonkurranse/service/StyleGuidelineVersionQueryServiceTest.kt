package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class StyleGuidelineVersionQueryServiceTest {
    @Test
    fun `checks whether a version label is already used by the requested guideline`() {
        val guidelineId = UUID.randomUUID()
        val versions =
            mockk<StyleGuidelineVersionRepository> {
                every { existsByGuidelineIdAndLabel(guidelineId, "2026") } returns true
            }
        val service =
            StyleGuidelineVersionQueryService(
                versions,
                mockk<StyleGuidelineSettingsRepository>(),
                mockk<StyleVersionSourceRepository>(),
                StyleVersionFingerprint(tools.jackson.databind.ObjectMapper()),
            )

        assertTrue(service.versionLabelExists(guidelineId, "2026"))
        verify { versions.existsByGuidelineIdAndLabel(guidelineId, "2026") }
    }
}
