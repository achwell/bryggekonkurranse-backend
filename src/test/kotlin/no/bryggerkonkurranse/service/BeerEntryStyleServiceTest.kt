package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.CompetitionStyleCategory
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.EntryStyleOption
import no.bryggerkonkurranse.repository.EntryStyleRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

class BeerEntryStyleServiceTest {
    @Test
    fun `lists only styles in competition categories`() {
        val versionId = UUID.randomUUID()
        val version =
            mockk<StyleGuidelineVersion> {
                every { id } returns versionId
            }
        val competition =
            mockk<Competition> {
                every { styleVersions } returns mutableSetOf(version)
                every { styleCategories } returns mutableSetOf(CompetitionStyleCategory(versionId, 2))
            }
        val allowed = styleOption(versionId, categoryNumber = 2)
        val excluded = styleOption(versionId, categoryNumber = 3)
        val styles =
            mockk<EntryStyleRepository> {
                every { listForVersions(setOf(versionId), null) } returns listOf(allowed, excluded)
            }
        val service = service(styles)

        assertEquals(listOf(allowed), service.listStyles(competition))
    }

    @Test
    fun `does not query styles when competition has no guideline versions`() {
        val competition =
            mockk<Competition> {
                every { styleVersions } returns mutableSetOf()
            }
        val styles = mockk<EntryStyleRepository>()

        assertEquals(emptyList<EntryStyleOption>(), service(styles).listStyles(competition))

        verify(exactly = 0) { styles.listForVersions(any(), any()) }
    }

    private fun service(styles: EntryStyleRepository) =
        BeerEntryStyleService(
            guidelines = mockk<StyleGuidelineRepository>(relaxed = true),
            guidelineSettings =
                mockk<StyleGuidelineSettingsRepository> {
                    every { defaultGuidelineId() } returns null
                },
            styles = styles,
        )

    private fun styleOption(
        versionId: UUID,
        categoryNumber: Int,
    ) = EntryStyleOption(
        styleId = UUID.randomUUID(),
        versionId = versionId,
        guidelineName = "Guideline",
        versionLabel = "2025",
        categoryNumber = categoryNumber,
        categoryName = "Category $categoryNumber",
        code = "${categoryNumber}A",
        name = "Style $categoryNumber",
        beverageType = BeverageType.BEER,
        abvMin = null,
        abvMax = null,
        ibuMin = null,
        ibuMax = null,
        ebcMin = null,
        ebcMax = null,
    )
}
