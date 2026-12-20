package no.bryggerkonkurranse.service

import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource

class NorwegianJudgeSheetContinuationRendererTest {
    @Test
    fun `long sections continue across pages with identifying headers`() {
        val bytes =
            PDDocument().use { document ->
                val font =
                    ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                        .inputStream
                        .use { PDType0Font.load(document, it) }
                NorwegianJudgeSheetContinuationRenderer(
                    document = document,
                    font = font,
                    code = "ABC123",
                    round = "Final",
                    text = { key, values ->
                        when (key) {
                            "backendPdfContinuation" -> "Continuation"
                            "backendPdfSample" -> "Sample ${values.toMap().getValue("code")}"
                            "backendPdfContinued" -> "Continued: ${values.toMap().getValue("label")}"
                            else -> key
                        }
                    },
                ).render(listOf("Feedback" to (1..100).map { "line $it" }))
                java.io.ByteArrayOutputStream().use { output ->
                    document.save(output)
                    output.toByteArray()
                }
            }

        Loader.loadPDF(bytes).use { pdf ->
            val text = PDFTextStripper().getText(pdf)
            assertTrue(pdf.numberOfPages > 1)
            assertTrue(text.contains("Continuation"))
            assertTrue(text.contains("Sample ABC123"))
            assertTrue(text.contains("Continued: Feedback"))
            assertTrue(text.contains("line 100"))
        }
    }
}
