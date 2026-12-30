package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.StyleCategory
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.StyleVersionSourceRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class StyleGuidelineSourceServiceTest {
    @Test
    fun `attaches a matching source as the original file`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val [guidelines, versions, sources] = repositories(guidelineId, versionId)
        val service = StyleGuidelineSourceService(guidelines, versions, sources, StyleGuidelineVersionValidator())

        service.attachOriginalSource(guidelineId, versionId, source(), positionalCodes = false)

        verify { sources.save(versionId, source(), originalFile = true) }
    }

    @Test
    fun `rejects attaching a second original source`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val [guidelines, versions, sources] = repositories(guidelineId, versionId, hasOriginal = true)
        val service = StyleGuidelineSourceService(guidelines, versions, sources, StyleGuidelineVersionValidator())

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.attachOriginalSource(guidelineId, versionId, source(), positionalCodes = false)
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { sources.save(any(), any(), any()) }
    }

    @Test
    fun `rejects a source without a matching style`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val [guidelines, versions, sources] = repositories(guidelineId, versionId)
        val service = StyleGuidelineSourceService(guidelines, versions, sources, StyleGuidelineVersionValidator())
        val different = source().copy(categories = listOf(StyleCategoryData(2, "Ale", listOf(BeerStyleData("B", "Test Ale")))))

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.attachOriginalSource(guidelineId, versionId, different, positionalCodes = false)
            }

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, failure.statusCode)
        verify(exactly = 0) { sources.save(any(), any(), any()) }
    }

    private fun repositories(
        guidelineId: UUID,
        versionId: UUID,
        hasOriginal: Boolean = false,
    ): Triple<StyleGuidelineRepository, StyleGuidelineVersionRepository, StyleVersionSourceRepository> {
        val guideline = StyleGuideline("Guideline", BeverageType.BEER)
        val version = mockk<StyleGuidelineVersion>()
        every { version.id } returns versionId
        every { version.label } returns "2026"
        val category = StyleCategory(version, 1, "Lager")
        category.styles += BeerStyle(category, "A", "Test Lager", null, null, null, null, null)
        every { version.categories } returns mutableListOf(category)
        val guidelines = mockk<StyleGuidelineRepository> { every { lockById(guidelineId) } returns guideline }
        val versions =
            mockk<StyleGuidelineVersionRepository> {
                every { findByGuidelineIdAndId(guidelineId, versionId) } returns version
            }
        val sources =
            mockk<StyleVersionSourceRepository>(relaxed = true) {
                every { hasOriginal(versionId) } returns hasOriginal
            }
        return Triple(guidelines, versions, sources)
    }

    private fun source() =
        StyleVersionWrite(
            label = "2026",
            categories = listOf(StyleCategoryData(1, "Lager", listOf(BeerStyleData("A", "Test Lager")))),
        )
}
