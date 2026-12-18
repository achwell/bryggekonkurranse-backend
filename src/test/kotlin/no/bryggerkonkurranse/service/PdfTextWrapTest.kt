package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource

class PdfTextWrapTest {
    @Test
    fun `collapses whitespace between words when wrapping`() =
        withWrapper { wrapper, _ ->
            assertEquals(listOf("one two"), wrapper.lines("  one   two  ", 500f, 10f))
        }

    @Test
    fun `preserves empty paragraphs`() =
        withWrapper { wrapper, _ ->
            assertEquals(listOf("first", "", "last"), wrapper.lines("first\n\nlast", 500f, 10f))
        }

    @Test
    fun `splits words that are wider than the line`() =
        withWrapper { wrapper, font ->
            val word = "W".repeat(20)
            val width = font.getStringWidth("W") * 10f / 1000 * 4.5f

            val lines = wrapper.lines(word, width, 10f)

            assertTrue(lines.size > 1)
            assertEquals(word, lines.joinToString(""))
            assertTrue(lines.all { it.length <= 4 })
        }

    @Test
    fun `replaces characters missing from font`() =
        withWrapper { wrapper, _ ->
            assertEquals(listOf("beer [U+1F37A]"), wrapper.lines("beer 🍺", 500f, 10f))
        }

    private fun withWrapper(block: (PdfTextWrap, PDType0Font) -> Unit) {
        PDDocument().use { document ->
            val font =
                ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                    .inputStream
                    .use { PDType0Font.load(document, it) }
            block(PdfTextWrap(font), font)
        }
    }
}
