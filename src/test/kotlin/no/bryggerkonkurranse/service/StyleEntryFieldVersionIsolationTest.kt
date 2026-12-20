package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toEntity
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleEntryField
import no.bryggerkonkurranse.model.StyleEntryFieldType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test
import java.util.UUID

class StyleEntryFieldVersionIsolationTest {
    @Test
    fun `editing copied field in one version leaves the other version unchanged`() {
        val fieldId = UUID.randomUUID()
        val categoryData =
            StyleCategoryData(
                number = 13,
                name = "Spesialøl",
                styles =
                    listOf(
                        BeerStyleData(
                            code = "A",
                            name = "Fruktøl",
                            entryFields = listOf(StyleEntryField(fieldId, "Frukt", StyleEntryFieldType.TEXT, true)),
                        ),
                    ),
            )
        val guideline = StyleGuideline("Norbrygg")
        val oldVersion = StyleGuidelineVersion(guideline, "2025")
        val newVersion = StyleGuidelineVersion(guideline, "2026")
        oldVersion.categories.add(categoryData.toEntity(oldVersion))
        newVersion.categories.add(categoryData.copy(styles = categoryData.styles.map { it.copy(code = "1") }).toEntity(newVersion))

        val oldFields =
            oldVersion.categories
                .single()
                .styles
                .single()
                .entryFields
        val newFields =
            newVersion.categories
                .single()
                .styles
                .single()
                .entryFields
        assertNotSame(oldFields, newFields)
        assertEquals(fieldId, oldFields.single().id)
        assertEquals(fieldId, newFields.single().id)

        newFields[0].label = "Frukt og grønnsaker"

        assertEquals("Frukt", oldFields.single().label)
        assertEquals("Frukt og grønnsaker", newFields.single().label)
    }
}
