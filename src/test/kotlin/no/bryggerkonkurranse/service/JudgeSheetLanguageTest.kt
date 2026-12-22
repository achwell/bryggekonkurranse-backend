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
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class JudgeSheetLanguageTest {
    private val messages = Messages()
    private val renderer = JudgeSheetPdf(NorwegianJudgeSheetPdf(messages), EnglishJudgeSheetPdf(messages))
    private val criterion = JudgeCriterion(4.0, "Detailed description", "Deduction reason")
    private val assessment =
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
    private val style =
        RegisteredBeerStyle(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "Guidelines",
            "2025",
            1,
            "Category",
            "A",
            "Example",
        )
    private val id = UUID.fromString("12345678-1234-1234-1234-123456789abc")

    @Test
    fun `English section builder maps assessment and review fields`() {
        val review = PublishedReview(16, "Overall feedback", "Final", CompletedJudgeSheet(assessment, LocalDate.of(2026, 11, 25)))

        val sections = EnglishJudgeSheetSections(messages).build("Competition", id, style, review, "Judge 2", Locale.ENGLISH)

        assertTrue(sections.contains("Competition" to "Competition"))
        assertTrue(sections.contains("Sample 123456781234" to ""))
        assertTrue(sections.any { it.second == "Final" })
        assertTrue(sections.any { it.second == "Judge 2" })
        assertTrue(sections.any { it.second == "Overall feedback" })
        assertTrue(sections.any { it.second == "4 / 15" })
    }

    @Test
    fun `English sheet contains all assessment fields and preserves long feedback`() {
        val feedback = (1..700).joinToString(" ") { "word$it" }
        val review = PublishedReview(16, feedback, "Final", CompletedJudgeSheet(assessment, LocalDate.of(2026, 11, 25)))
        val bytes = renderer.render("Competition", listOf(JudgeSheetGroup(id, style, listOf(review))), Locale.ENGLISH)
        Loader.loadPDF(bytes).use { pdf ->
            val text = PDFTextStripper().getText(pdf)
            assertTrue(pdf.numberOfPages > 1)
            assertEquals("Judging sheet – Competition", pdf.documentInformation.title)
            listOf(
                "Judging sheet",
                "Sample 123456781234",
                "Competition",
                "Category",
                "1A",
                "Example",
                "Final",
                "25/11/2026",
                "BJCP",
                "Can",
                "Normal",
                "Container note",
                "Aroma / bouquet",
                "Appearance",
                "Colour",
                "Amber",
                "Clarity",
                "Clear",
                "Particles",
                "Flavour",
                "Mouthfeel",
                "Body",
                "Carbonation",
                "High",
                "Deduction reason",
                "word1",
                "word700",
                "Total score 16 out of 50",
            ).forEach { assertTrue(text.contains(it), "Missing $it from English PDF") }
            val withoutHeaders = text.replace("Judging sheet", "").replace("123456781234", "").replace(Regex("\\s+"), "")
            assertTrue(withoutHeaders.contains(feedback.replace(Regex("\\s+"), "")))
        }
    }

    @Test
    fun `Norwegian sheet retains template and continuation`() {
        val feedback = (1..1_500).joinToString(" ") { "longtext$it" }
        val review = PublishedReview(16, feedback, "Finale", CompletedJudgeSheet(assessment, LocalDate.of(2026, 11, 25)))
        val bytes = renderer.render("Konkurranse", listOf(JudgeSheetGroup(id, style, listOf(review))), Locale.forLanguageTag("nb"))
        Loader.loadPDF(bytes).use { pdf ->
            val text = PDFTextStripper().getText(pdf)
            assertEquals("Dommerskjema – Konkurranse", pdf.documentInformation.title)
            assertTrue(pdf.numberOfPages > 2, "Long feedback should span multiple continuation pages")
            assertTrue(text.contains("Dommerskjema – fortsettelse"))
            assertTrue(text.contains("Prøve 123456781234"))
            assertTrue(text.contains("25.11.2026"))
            assertTrue(text.contains("longtext1"))
            assertTrue(text.contains("longtext1500"))
        }
    }
}
