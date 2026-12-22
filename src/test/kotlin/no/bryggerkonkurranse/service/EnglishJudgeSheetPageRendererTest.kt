package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource

class EnglishJudgeSheetPageRendererTest {
    @Test
    fun `starts a new page when the review sections overflow`() {
        PDDocument().use { document ->
            val font =
                ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                    .inputStream
                    .use { PDType0Font.load(document, it) }
            val sections = List(70) { "Feedback" to "Review note" }

            EnglishJudgeSheetPageRenderer().render(document, font, "Judging sheet", "ABC123", sections)

            assertTrue(document.numberOfPages > 1)
            val text = PDFTextStripper().getText(document)
            assertEquals(document.numberOfPages, text.split("Judging sheet").size - 1)
            assertTrue(text.contains("ABC123"))
        }
    }
}
