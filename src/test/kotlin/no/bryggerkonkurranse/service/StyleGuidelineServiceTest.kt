package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleGuidelineWrite
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class StyleGuidelineServiceTest {
    @Test
    fun `rejects guideline changes while entries use one of its versions`() {
        val guidelineId = UUID.randomUUID()
        val guideline = mockk<StyleGuideline> {
            every { name } returns "Existing"
            every { beverageType } returns BeverageType.BEER
        }
        val guidelines = mockk<StyleGuidelineRepository> {
            every { lockById(guidelineId) } returns guideline
        }
        val entries = mockk<BeerEntryRepository> {
            every { existsByStyleVersionGuidelineId(guidelineId) } returns true
        }
        val service =
            StyleGuidelineService(
                entries = entries,
                guidelines = guidelines,
                settings = mockk(relaxed = true),
                versionService = mockk(),
            )

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.updateGuideline(guidelineId, StyleGuidelineWrite(name = "Renamed"))
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
        verify(exactly = 0) { guidelines.saveAndFlush(any()) }
    }
}
