package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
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
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal data class JudgeSheetGroup(
    val entryId: UUID,
    val style: RegisteredBeerStyle,
    val reviews: List<PublishedReview>,
    val showJudgeNames: Boolean = false,
)

@Component
class JudgeSheetPdf(
    private val englishPdf: EnglishJudgeSheetPdf,
    private val messages: Messages,
) {
    private val template by lazy { ClassPathResource("pdf/Dommerskjema.pdf").contentAsByteArray }
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu")

    private fun nb(
        key: String,
        vararg values: Pair<String, String>,
    ) = messages.text(Locale.forLanguageTag("nb"), key, values.toMap())

    internal fun render(
        competition: String,
        groups: List<JudgeSheetGroup>,
        locale: Locale,
    ): ByteArray = if (locale.language == "en") englishPdf.render(competition, groups, locale) else renderNorwegian(competition, groups)

    private fun renderNorwegian(
        competition: String,
        groups: List<JudgeSheetGroup>,
    ): ByteArray =
        Loader.loadPDF(template).use { source ->
            PDDocument().use { document ->
                val font =
                    ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                        .inputStream
                        .use { PDType0Font.load(document, it) }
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
                                val judgeLabel = review.judgeLabel(showJudgeNames, index + 1) { nb("backendPdfAnonymous", "number" to it) }
                                fill(SheetPage(stream, font, ::nb), competition, style, code, review, judgeLabel)
                            }
                        if (overflow.isNotEmpty()) {
                            addContinuation(
                                document,
                                font,
                                code,
                                review.roundName ?: nb("backendPdfReviewNumber", "number" to "${index + 1}"),
                                overflow,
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

    private fun fill(
        page: SheetPage,
        competition: String,
        style: RegisteredBeerStyle,
        code: String,
        review: PublishedReview,
        judgeLabel: String,
    ): List<Pair<String, List<String>>> =
        with(page) {
            val sheet = checkNotNull(review.sheet)
            val a = sheet.assessment
            field(nb("backendPdfCompetition"), competition, 237f, 772f, 134f, 1)
            field(nb("backendPdfCategory"), style.categoryName, 265f, 750f, 106f, 1)
            field(nb("judge"), judgeLabel, 243f, 728f, 151f, 1)
            text(code, 448f, 772f)
            val styleCode = if (style.code.matches(Regex("[MC]\\d+[A-Z]"))) style.code else "${style.categoryNumber}${style.code}"
            field(nb("backendPdfStyle"), "$styleCode · ${style.name}", 417f, 750f, 135f, 1)
            text(sheet.date.format(dateFormat), 408f, 728f)
            review.roundName?.let { field(nb("backendPdfRound"), nb("backendPdfRoundValue", "round" to it), 179f, 782f, 374f, 1) }

            mark(listOf(179f, 271f, 342f, 413f, 484f)[a.qualification.ordinal], 694f)
            mark(listOf(233f, 284f, 334f)[a.container.ordinal], 656f)
            mark(listOf(233f, 261f, 301f, 331f)[a.fill.ordinal], 645f)
            field(nb("backendPdfContainerComment"), a.containerComment, 385f, 644f, 166f, 2)
            text(checkNotNull(a.aroma.score).toInt().toString(), 517f, 620f)
            field(nb("backendPdfAroma"), a.aroma.description, 179f, 592f, 373f, 3, 15f)
            field(nb("backendPdfAromaDeduction"), a.aroma.deduction, 179f, 531f, 373f, 2, 15f)

            text(checkNotNull(a.appearance.score).toInt().toString(), 517f, 498f)
            mark(
                listOf(214f, 268f, 311f, 360f, 408f, 466f, 214f, 276f, 376f, 448f, 481f, 514f)[a.color.ordinal],
                if (a.color.ordinal < 6) 484f else 473f,
            )
            mark(listOf(214f, 244f, 295f, 359f, 419f)[a.clarity.ordinal], 462f)
            if (a.particles) mark(456f, 462f)
            field(nb("backendPdfFoam"), a.appearance.description, 211f, 451f, 341f, 1)

            text(checkNotNull(a.flavor.score).toInt().toString(), 517f, 426f)
            field(nb("backendPdfFlavor"), a.flavor.description, 179f, 398f, 373f, 5, 15f)
            field(nb("backendPdfFlavorDeduction"), a.flavor.deduction, 179f, 307f, 373f, 2, 15f)

            text(checkNotNull(a.mouthfeel.score).toInt().toString(), 517f, 274f)
            mark(listOf(233f, 262f, 306f)[a.body.ordinal], 260f)
            mark(listOf(233f, 262f, 290f, 332f, 233f)[a.carbonation.ordinal], if (a.carbonation.ordinal == 4) 238f else 249f)
            field(nb("backendPdfMouthfeel"), a.mouthfeel.description, 385f, 248f, 166f, 2)
            field(nb("backendPdfFeedback"), review.feedback, 179f, 199f, 373f, 5, 15f)
            text(review.score.toString(), 514f, 118f)

            if (overflow.isNotEmpty()) text(nb("backendPdfOverflow"), 179f, 102f, 8f)
            overflow
        }

    private fun addContinuation(
        document: PDDocument,
        font: PDType0Font,
        code: String,
        round: String,
        sections: List<Pair<String, List<String>>>,
    ) {
        var stream: PDPageContentStream? = null
        try {
            var y = 0f

            fun newPage(): SheetPage {
                stream?.close()
                stream = null
                val page = PDPage(PDRectangle.A4)
                document.addPage(page)
                val content = PDPageContentStream(document, page)
                stream = content
                return SheetPage(content, font, ::nb).also {
                    it.text(nb("backendPdfContinuation"), 48f, 790f, 18f)
                    it.text(nb("backendPdfSample", "code" to code), 48f, 765f, 11f)
                    it.lines(round, 498f, 10f).forEachIndexed { index, line ->
                        it.text(line, 48f, 748f - 13 * index, 10f)
                    }
                    y = 710f
                }
            }

            var layout = newPage()
            sections.forEach { (label, lines) ->
                if (y < 79f) layout = newPage()
                layout.text(label, 48f, y, 11f)
                y -= 16f
                lines.forEach { line ->
                    if (y < 52f) {
                        layout = newPage()
                        layout.text(nb("backendPdfContinued", "label" to label), 48f, y, 11f)
                        y -= 16f
                    }
                    layout.text(line, 48f, y, 10f)
                    y -= 14f
                }
                y -= 12f
            }
        } finally {
            stream?.close()
        }
    }

    private class SheetPage(
        private val stream: PDPageContentStream,
        private val font: PDType0Font,
        private val nb: (String, Array<out Pair<String, String>>) -> String,
    ) {
        val overflow = mutableListOf<Pair<String, List<String>>>()

        fun text(
            value: String,
            x: Float,
            y: Float,
            size: Float = 9f,
        ) {
            stream.beginText()
            stream.setFont(font, size)
            stream.newLineAtOffset(x, y)
            stream.showText(value)
            stream.endText()
        }

        fun mark(
            x: Float,
            y: Float,
        ) {
            stream.setLineWidth(1f)
            stream.moveTo(x + 1, y + 3)
            stream.lineTo(x + 3, y + 1)
            stream.lineTo(x + 7, y + 6)
            stream.stroke()
        }

        fun field(
            label: String,
            value: String?,
            x: Float,
            y: Float,
            width: Float,
            rows: Int,
            spacing: Float = 11f,
        ) {
            if (value.isNullOrBlank()) return
            val wrapped = lines(value, width, 9f)
            wrapped.take(rows).forEachIndexed { index, line -> text(line, x, y - spacing * index) }
            if (wrapped.size > rows) extra(nb("backendPdfContinued", arrayOf("label" to label)), wrapped.drop(rows).joinToString("\n"))
        }

        fun extra(
            label: String,
            value: String?,
        ) {
            if (!value.isNullOrBlank()) overflow.add(label to lines(value, 498f, 10f))
        }

        fun lines(
            value: String,
            width: Float,
            size: Float,
        ): List<String> = PdfTextWrap(font).lines(value, width, size)
    }
}
