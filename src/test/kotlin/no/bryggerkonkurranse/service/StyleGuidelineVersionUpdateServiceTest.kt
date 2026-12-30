package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.StyleCategory
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.BeerStyleData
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
import tools.jackson.databind.ObjectMapper
import java.util.UUID

class StyleGuidelineVersionUpdateServiceTest {
    @Test
    fun `updates existing style and saves its previous content as import baseline`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val version = version(versionId)
        val storedSource = slot<StyleVersionWrite>()
        val [guidelines, versions, _] = repositories(guidelineId, versionId, version)
        val sourcesWithCapture =
            mockk<StyleVersionSourceRepository>(relaxed = true) {
                every { find(versionId) } returns null
                every { save(versionId, capture(storedSource), false) } returns Unit
            }
        val updateService = service(guidelines, versions, sourcesWithCapture)
        val body = StyleVersionWrite(" 2026 ", listOf(StyleCategoryData(1, "New Lager", listOf(BeerStyleData("B", "New style")))))

        updateService.update(guidelineId, versionId, body, ifMatch = "*")

        assertEquals("New Lager", version.categories.single().name)
        assertEquals(
            "B",
            version.categories
                .single()
                .styles
                .single()
                .code,
        )
        assertEquals("2025", storedSource.captured.label)
        assertEquals(
            "A",
            storedSource.captured.categories
                .single()
                .styles
                .single()
                .code,
        )
        verify { version.label = "2026" }
        verify { versions.flush() }
    }

    @Test
    fun `rejects stale entity tags before mutating the version`() {
        val guidelineId = UUID.randomUUID()
        val versionId = UUID.randomUUID()
        val version = version(versionId)
        val [guidelines, versions, sources] = repositories(guidelineId, versionId, version)
        mockkStatic("no.bryggerkonkurranse.configuration.BackendTextKt")
        try {
            every { no.bryggerkonkurranse.configuration.backendText("backendVersionChanged") } returns "Version changed"
            val failure =
                assertThrows(ResponseStatusException::class.java) {
                    service(guidelines, versions, sources).update(
                        guidelineId,
                        versionId,
                        StyleVersionWrite("2026", emptyList()),
                        ifMatch = "\"stale\"",
                    )
                }

            assertEquals(HttpStatus.PRECONDITION_FAILED, failure.statusCode)
            verify(exactly = 0) { versions.flush() }
            verify(exactly = 0) { sources.save(any(), any(), any()) }
        } finally {
            unmockkStatic("no.bryggerkonkurranse.configuration.BackendTextKt")
        }
    }

    private fun version(versionId: UUID): StyleGuidelineVersion {
        val version = mockk<StyleGuidelineVersion>(relaxed = true)
        every { version.id } returns versionId
        every { version.label } returns "2025"
        val category = StyleCategory(version, 1, "Old Lager")
        category.styles += BeerStyle(category, "A", "Old style", null, null, null, null, null)
        every { version.categories } returns mutableListOf(category)
        return version
    }

    private fun repositories(
        guidelineId: UUID,
        versionId: UUID,
        version: StyleGuidelineVersion,
    ): Triple<StyleGuidelineRepository, StyleGuidelineVersionRepository, StyleVersionSourceRepository> {
        val guidelines = mockk<StyleGuidelineRepository> { every { lockById(guidelineId) } returns mockk<StyleGuideline>() }
        val versions =
            mockk<StyleGuidelineVersionRepository>(relaxed = true) {
                every { findByGuidelineIdAndId(guidelineId, versionId) } returns version
                every { existsByGuidelineIdAndLabelAndIdNot(guidelineId, any(), versionId) } returns false
            }
        val sources =
            mockk<StyleVersionSourceRepository>(relaxed = true) {
                every { find(versionId) } returns null
            }
        return Triple(guidelines, versions, sources)
    }

    private fun service(
        guidelines: StyleGuidelineRepository,
        versions: StyleGuidelineVersionRepository,
        sources: StyleVersionSourceRepository,
    ) = StyleGuidelineVersionUpdateService(
        guidelines,
        versions,
        sources,
        StyleVersionFingerprint(ObjectMapper()),
        StyleGuidelineVersionValidator(),
    )
}
