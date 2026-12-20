package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleEntryField
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class StyleGuidelineVersionValidatorTest {
    private val validator = StyleGuidelineVersionValidator()

    @Test
    fun `rejects duplicate category numbers`() {
        val body = StyleVersionWrite("2026", listOf(category(1), category(1, name = "Duplicate")))

        assertBadRequest { validator.validate(body) }
    }

    @Test
    fun `rejects duplicate style codes within a category`() {
        val body = StyleVersionWrite("2026", listOf(category(1, styles = listOf(style("A"), style("A")))))

        assertBadRequest { validator.validate(body) }
    }

    @Test
    fun `rejects duplicate entry field identifiers within a style`() {
        val fieldId = UUID.randomUUID()
        val fields = listOf(field(fieldId), field(fieldId))
        val body = StyleVersionWrite("2026", listOf(category(1, styles = listOf(style("A", fields)))))

        assertBadRequest { validator.validate(body) }
    }

    @Test
    fun `rejects reversed style ranges`() {
        val body =
            StyleVersionWrite(
                "2026",
                listOf(category(1, styles = listOf(style("A", vitals = StyleVitalsData(ogMin = 1.050, ogMax = 1.040))))),
            )

        assertBadRequest { validator.validate(body) }
    }

    @Test
    fun `returns categories when all category and style values are valid`() {
        val categories = listOf(category(1, styles = listOf(style("A"))), category(2, styles = listOf(style("B"))))

        assertEquals(categories, validator.validate(StyleVersionWrite("2026", categories)))
    }

    private fun assertBadRequest(action: () -> Unit) {
        val failure = assertThrows(ResponseStatusException::class.java, action)
        assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
    }

    private fun category(
        number: Int,
        name: String = "Category $number",
        styles: List<BeerStyleData> = emptyList(),
    ) = StyleCategoryData(number = number, name = name, styles = styles)

    private fun style(
        code: String,
        fields: List<StyleEntryField> = emptyList(),
        vitals: StyleVitalsData? = null,
    ) = BeerStyleData(code = code, name = "Style $code", entryFields = fields, vitals = vitals)

    private fun field(id: UUID) = StyleEntryField(id, "Field", StyleEntryFieldType.TEXT, required = false)
}
