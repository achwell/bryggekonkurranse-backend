package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.util.PdfFontLoader
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.UUID

@Component
class NorwegianJudgeSheetPdf(
    private val messages: Messages,
) {
    private val template by lazy { ClassPathResource("pdf/Dommerskjema.pdf").contentAsByteArray }
    private val pageRenderer = NorwegianJudgeSheetPageRenderer(::nb)

    private fun nb(
        key: String,
        vararg values: Pair<String, String>,
    ) = messages.text(Locale.forLanguageTag("nb"), key, values.toMap())

    internal fun render(
        competition: String,
        groups: List<JudgeSheetGroup>,
    ): ByteArray =
        Loader.loadPDF(template).use { source ->
            PDDocument().use { document ->
                val font = PdfFontLoader.loadLiberationSansRegular(document)
                val templatePage = source.getPage(0)
                document.documentInformation.title = nb("backendPdfTitle", "competition" to competition)
                groups.forEach { (entryId, style, reviews, showJudgeNames) ->
                    val code =
                        entryId
                            .toString()
                            .replace("-", "")
                            .take(12)
                            .uppercase()
                    reviews.forEachIndexed { index, review ->
                        // Import a fresh copy of the original page for each published assessment.
                        val page = document.importPage(templatePage)
                        page.resources = templatePage.resources
                        val overflow =
                            PDPageContentStream(document, page, AppendMode.APPEND, true, true).use { stream ->
                                val judgeLabel =
                                    review.judgeLabel(showJudgeNames = showJudgeNames, fallbackNumber = index + 1) {
                                        nb("backendPdfAnonymous", "number" to it)
                                    }
                                pageRenderer.render(
                                    stream = stream,
                                    font = font,
                                    competition = competition,
                                    style = style,
                                    code = code,
                                    review = review,
                                    judgeLabel = judgeLabel,
                                )
                            }
                        if (overflow.isNotEmpty()) {
                            addContinuation(
                                document = document,
                                font = font,
                                code = code,
                                round = review.roundName ?: nb("backendPdfReviewNumber", "number" to "${index + 1}"),
                                sections = overflow,
                            )
                        }
                    }
                }
                ByteArrayOutputStream().use { output ->
                    document.save(output)
                    output.toByteArray()
                }
            }
        }

    private fun addContinuation(
        document: PDDocument,
        font: PDType0Font,
        code: String,
        round: String,
        sections: List<Pair<String, List<String>>>,
    ) {
        NorwegianJudgeSheetContinuationRenderer(
            document = document,
            font = font,
            code = code,
            round = round,
            text = ::nb,
        ).render(sections)
    }

}
