package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.model.PublishedCompetitionResults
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

    fun render(
        name: String,
        results: PublishedCompetitionResults,
        reviews: Map<String, List<CompetitionReportReview>>,
        locale: Locale,
    ): ByteArray =
        PDDocument().use { doc ->
            val regular = loadFont(doc, "LiberationSans-Regular.ttf")
            doc.documentInformation.title = messages.text(locale, "backendReportTitle", mapOf("competition" to name))
            var page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            var stream = PDPageContentStream(doc, page)
            var y = 790f

            fun text(
                value: String,
                x: Float,
                size: Float = 9f,
                font: PDFont = regular,
            ) {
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
            text(name, 42f, 20f, regular)
            y -= 28f
            text(messages.text(locale, "backendReportSubtitle", mapOf("count" to "${results.results.size}")), 42f, 11f)
            y -= 24f
            text(messages.text(locale, "backendReportRank"), 42f, 9f, regular)
            text(messages.text(locale, "backendReportBeerBrewery"), 90f, 9f, regular)
            text(
                messages.text(locale, "backendReportStyle"),
                335f,
                9f,
                regular,
            )
            text(messages.text(locale, "backendReportScore"), 465f, 9f, regular)
            text(messages.text(locale, "backendReportReviews"), 520f, 9f, regular)
            y -= 18f
            results.results.forEach { (val entryId, val rank, val name1 = name, val style, val averageScore, val reviewCount, val breweryName) ->
                if (y < 48f) nextPage()
                text("$rank.", 42f)
                text(name1 + (breweryName?.let { " / $it" } ?: ""), 90f)
                text("${style.categoryNumber}${style.code} ${style.name}", 335f)
                text(String.format(locale, "%.2f", averageScore), 465f)
                text(reviewCount.toString(), 520f)
                y -= 17f
                reviews[entryId.toString()].orEmpty().forEach { (val round, val score, val feedback) ->
                    if (y < 60f) nextPage()
                    text(messages.text(locale, "backendReportRoundScore", mapOf("round" to round, "score" to "$score")), 90f, 8f)
                    y -= 12f
                    feedback.lineSequence().forEach { feedbackLine ->
                        if (y < 48f) nextPage()
                        text(messages.text(locale, "backendReportFeedback", mapOf("feedback" to feedbackLine)), 105f, 8f)
                        y -= 12f
                    }
                }
            }
            stream.close()
            ByteArrayOutputStream().use { output ->
                doc.save(output)
                output.toByteArray()
            }
        }

    private fun loadFont(
        doc: PDDocument,
        file: String,
    ): PDFont = ClassPathResource("org/apache/pdfbox/resources/ttf/$file").inputStream.use { PDType0Font.load(doc, it) }
}
