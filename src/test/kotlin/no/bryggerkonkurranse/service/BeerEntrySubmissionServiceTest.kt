package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.StyleCategory
import no.bryggerkonkurranse.entity.StyleFieldDefinition
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.repository.EntryStyleRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class BeerEntrySubmissionServiceTest {
    private val service = BeerEntrySubmissionService(mockk<EntryStyleRepository>(relaxed = true))

    @Test
    fun `records and trims submitted required text fields`() {
        val styleId = UUID.randomUUID()
        val guidelineId = UUID.randomUUID()
        val fieldId = UUID.randomUUID()
        val field = StyleFieldDefinition(fieldId, "Fruit", StyleEntryFieldType.TEXT, required = true)
        val style = styleWithFields(field, styleId = styleId, guidelineId = guidelineId)

        val recorded = service.recordFields(style, mapOf(fieldId to "  Raspberry  "))

        assertEquals(1, recorded.size)
        assertEquals(styleId, recorded.single().styleId)
        assertEquals(fieldId, recorded.single().fieldId)
        assertEquals("Raspberry", recorded.single().value)
    }

    @Test
    fun `keeps recorded fields in guideline order`() {
        val first = StyleFieldDefinition(UUID.randomUUID(), "First", StyleEntryFieldType.TEXT, required = true)
        val second = StyleFieldDefinition(UUID.randomUUID(), "Second", StyleEntryFieldType.TEXT, required = true)
        val style = styleWithFields(first, second)

        val recorded = service.recordFields(style, mapOf(first.id to "one", second.id to "two"))

        assertEquals(listOf(first.id, second.id), recorded.map { it.fieldId })
    }

    @Test
    fun `rejects missing required text fields`() {
        val field = StyleFieldDefinition(UUID.randomUUID(), "Fruit", StyleEntryFieldType.TEXT, required = true)

        val failure = assertThrows(ResponseStatusException::class.java) { service.recordFields(styleWithFields(field), emptyMap()) }

        assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
    }

    private fun styleWithFields(
        vararg fields: StyleFieldDefinition,
        styleId: UUID = UUID.randomUUID(),
        guidelineId: UUID = UUID.randomUUID(),
    ): BeerStyle {
        val guidelineMock = mockk<StyleGuideline> { every { id } returns guidelineId }
        val versionMock = mockk<StyleGuidelineVersion> { every { guideline } returns guidelineMock }
        val categoryMock = mockk<StyleCategory> { every { version } returns versionMock }
        return mockk {
            every { id } returns styleId
            every { entryFields } returns fields.toMutableList()
            every { category } returns categoryMock
        }
    }
}
