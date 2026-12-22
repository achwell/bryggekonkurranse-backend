package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.JudgeCriterion
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.JudgeSheet
import no.bryggerkonkurranse.model.SampleBody
import no.bryggerkonkurranse.model.SampleCarbonation
import no.bryggerkonkurranse.model.SampleClarity
import no.bryggerkonkurranse.model.SampleColor
import no.bryggerkonkurranse.model.SampleContainer
import no.bryggerkonkurranse.model.SampleFill
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class NorwegianJudgeSheetPageRendererTest {
    @Test
    fun `page renderer writes form fields and returns overflow for continuation rendering`() {
        val messages = Messages()
        val translate: (String, Array<out Pair<String, String>>) -> String = { key, values ->
            messages.text(Locale.forLanguageTag("nb"), key, values.toMap())
        }
        val criterion = JudgeCriterion(4.0, "Detailed description", "Deduction reason")
        val assessment =
            JudgeSheet(
                JudgeQualification.BJCP,
                SampleContainer.CAN,
                SampleFill.NORMAL,
                "Container note",
                criterion,
                criterion,
                SampleColor.AMBER,
                SampleClarity.CLEAR,
                true,
                criterion,
                criterion,
                SampleBody.MEDIUM,
                SampleCarbonation.HIGH,
            )
        val style = RegisteredBeerStyle(UUID.randomUUID(), UUID.randomUUID(), "Guidelines", "2025", 1, "Category", "A", "Example")
        val review =
            PublishedReview(
                score = 16,
                feedback = (1..100).joinToString(" ") { "word$it" },
                roundName = "Finale",
                sheet = CompletedJudgeSheet(assessment, LocalDate.of(2026, 11, 25)),
            )

        val bytes =
            PDDocument().use { document ->
                val page = PDPage().also(document::addPage)
                val font =
                    ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                        .inputStream
                        .use { PDType0Font.load(document, it) }
                val overflow =
                    PDPageContentStream(document, page).use { stream ->
                        NorwegianJudgeSheetPageRenderer(translate).render(
                            stream = stream,
                            font = font,
                            competition = "Konkurranse",
                            style = style,
                            code = "123456781234",
                            review = review,
                            judgeLabel = "BJCP",
                        )
                    }
                assertTrue(overflow.isNotEmpty())
                assertTrue(overflow.any { [_, lines] -> lines.any { "word100" in it } })
                ByteArrayOutputStream().use { output ->
                    document.save(output)
                    output.toByteArray()
                }
            }

        Loader.loadPDF(bytes).use { document ->
            val text = PDFTextStripper().getText(document)
            assertTrue(text.contains("Konkurranse"))
            assertTrue(text.contains("1A"))
            assertTrue(text.contains("word1"))
        }
    }
}
