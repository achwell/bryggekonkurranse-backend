package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.configuration.Messages
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.util.Locale

@Component
class CompetitionReportPdf {
    private val messages = Messages()
    fun render(name: String, results: PublishedCompetitionResults, reviews: Map<String, List<CompetitionReportReview>>, locale: Locale): ByteArray = PDDocument().use { doc ->
        val regular = loadFont(doc, "LiberationSans-Regular.ttf")
        val bold = regular
        doc.documentInformation.title = messages.text(locale, "backendReportTitle", mapOf("competition" to name))
        var page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        var stream = PDPageContentStream(doc, page)
        var y = 790f
        fun text(value: String, x: Float, size: Float = 9f, font: PDFont = regular) {
            stream.beginText()
            stream.setFont(font, size)
            stream.newLineAtOffset(x, y)
            stream.showText(value.take(90))
            stream.endText()
        }
        fun nextPage() {
            stream.close()
            page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            stream = PDPageContentStream(doc, page)
            y = 790f
        }
        text(name, 42f, 20f, bold); y -= 28f
        text(messages.text(locale, "backendReportSubtitle", mapOf("count" to "${results.results.size}")), 42f, 11f); y -= 24f
        text(messages.text(locale, "backendReportRank"), 42f, 9f, bold); text(messages.text(locale, "backendReportBeerBrewery"), 90f, 9f, bold); text(messages.text(locale, "backendReportStyle"), 335f, 9f, bold); text(messages.text(locale, "backendReportScore"), 465f, 9f, bold); text(messages.text(locale, "backendReportReviews"), 520f, 9f, bold); y -= 18f
        results.results.forEach { row ->
            if (y < 48f) nextPage()
            text("${row.rank}.", 42f)
            text(row.name + (row.breweryName?.let { " / $it" } ?: ""), 90f)
            text("${row.style.categoryNumber}${row.style.code} ${row.style.name}", 335f)
            text(String.format(locale, "%.2f", row.averageScore), 465f)
            text(row.reviewCount.toString(), 520f)
            y -= 17f
            reviews[row.entryId.toString()].orEmpty().forEach { review ->
                if (y < 60f) nextPage()
                text(messages.text(locale, "backendReportRoundScore", mapOf("round" to review.round, "score" to "${review.score}")), 90f, 8f)
                y -= 12f
                review.feedback.lineSequence().forEach { feedbackLine ->
                    if (y < 48f) nextPage()
                    text(messages.text(locale, "backendReportFeedback", mapOf("feedback" to feedbackLine)), 105f, 8f)
                    y -= 12f
                }
            }
        }
        stream.close()
        ByteArrayOutputStream().use { output -> doc.save(output); output.toByteArray() }
    }

    private fun loadFont(doc: PDDocument, file: String): PDFont =
        ClassPathResource("org/apache/pdfbox/resources/ttf/$file").inputStream.use { PDType0Font.load(doc, it) }
}
