package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class StyleGuidelineVersionServiceTest {
    @Test
    fun `sets default version only after finding it under the guideline`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val guideline = mockk<StyleGuideline>()
        val version = mockk<StyleGuidelineVersion>()
        val guidelines =
            mockk<StyleGuidelineRepository> {
                every { lockById(guidelineId) } returns guideline
            }
        val versions =
            mockk<StyleGuidelineVersionRepository> {
                every { findByGuidelineIdAndId(guidelineId, versionId) } returns version
            }
        val settings = mockk<StyleGuidelineSettingsRepository>(relaxed = true)
        val service = service(guidelines, versions, settings)

        service.setDefaultVersion(guidelineId, versionId)

        verify { settings.setDefaultVersion(guidelineId, versionId) }
    }

    @Test
    fun `rejects duplicate category numbers before saving a version`() {
        val guidelineId = UUID.randomUUID()
        val guideline =
            mockk<StyleGuideline> {
                every { id } returns guidelineId
            }
        val guidelines =
            mockk<StyleGuidelineRepository> {
                every { lockById(guidelineId) } returns guideline
            }
        val versions = mockk<StyleGuidelineVersionRepository>(relaxed = true)
        val service = service(guidelines, versions, mockk(relaxed = true))
        val body =
            StyleVersionWrite(
                label = "2026",
                categories =
                    listOf(
                        StyleCategoryData(number = 1, name = "First", styles = emptyList()),
                        StyleCategoryData(number = 1, name = "Duplicate", styles = emptyList()),
                    ),
            )

        val failure = assertThrows(ResponseStatusException::class.java) { service.createVersion(guidelineId, body) }

        assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
        verify(exactly = 0) { versions.saveAndFlush(any()) }
    }

    private fun service(
        guidelines: StyleGuidelineRepository,
        versions: StyleGuidelineVersionRepository,
        settings: StyleGuidelineSettingsRepository,
    ) = StyleGuidelineVersionService(
        guidelines = guidelines,
        versions = versions,
        settings = settings,
        sources = mockk<StyleVersionSourceRepository>(relaxed = true),
        validator = StyleGuidelineVersionValidator(),
    )
}
