package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource

class PdfPageCanvasTest {
    @Test
    fun `field wraps text and reports lines that overflow its allotted rows`() {
        PDDocument().use { document ->
            val font =
                ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                    .inputStream
                    .use { PDType0Font.load(document, it) }
            val page = PDPage().also(document::addPage)
            PDPageContentStream(document, page).use { stream ->
                val canvas = PdfPageCanvas(stream, font) { key, values -> "$key:${values.single().second}" }

                canvas.field(label = "Description", value = "one two three four", x = 48f, y = 700f, width = 25f, rows = 1)

                assertTrue(
                    canvas.overflow
                        .single()
                        .first
                        .endsWith(":Description"),
                )
                assertTrue(
                    canvas.overflow
                        .single()
                        .second
                        .any { "four" in it },
                )
            }
        }
    }
}
