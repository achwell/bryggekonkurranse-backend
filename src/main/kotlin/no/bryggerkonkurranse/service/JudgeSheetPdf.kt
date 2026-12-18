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
                                val judgeLabel =
                                    review.judgeLabel(showJudgeNames = showJudgeNames, fallbackNumber = index + 1) {
                                        nb("backendPdfAnonymous", "number" to it)
                                    }
                                fill(
                                    page = SheetPage(stream, font, ::nb),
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

    private fun fill(
        page: SheetPage,
        competition: String,
        style: RegisteredBeerStyle,
        code: String,
        review: PublishedReview,
        judgeLabel: String,
    ): List<Pair<String, List<String>>> =
        with(page) {
            (val a = assessment, val date) = checkNotNull(review.sheet)
            field(label = nb("backendPdfCompetition"), value = competition, x = 237f, y = 772f, width = 134f, rows = 1)
            field(label = nb("backendPdfCategory"), value = style.categoryName, x = 265f, y = 750f, width = 106f, rows = 1)
            field(label = nb("judge"), value = judgeLabel, x = 243f, y = 728f, width = 151f, rows = 1)
            text(code, 448f, 772f)
            val styleCode = if (style.code.matches(Regex("[MC]\\d+[A-Z]"))) style.code else "${style.categoryNumber}${style.code}"
            field(label = nb("backendPdfStyle"), value = "$styleCode · ${style.name}", x = 417f, y = 750f, width = 135f, rows = 1)
            text(date.format(dateFormat), 408f, 728f)
            review.roundName?.let {
                field(
                    label = nb("backendPdfRound"),
                    value = nb("backendPdfRoundValue", "round" to it),
                    x = 179f,
                    y = 782f,
                    width = 374f,
                    rows = 1,
                )
            }

            mark(x = listOf(179f, 271f, 342f, 413f, 484f)[a.qualification.ordinal], y = 694f)
            mark(x = listOf(233f, 284f, 334f)[a.container.ordinal], y = 656f)
            mark(x = listOf(233f, 261f, 301f, 331f)[a.fill.ordinal], y = 645f)
            field(label = nb("backendPdfContainerComment"), value = a.containerComment, x = 385f, y = 644f, width = 166f, rows = 2)
            text(checkNotNull(a.aroma.score).toInt().toString(), 517f, 620f)
            field(label = nb("backendPdfAroma"), value = a.aroma.description, x = 179f, y = 592f, width = 373f, rows = 3, spacing = 15f)
            field(
                label = nb("backendPdfAromaDeduction"),
                value = a.aroma.deduction,
                x = 179f,
                y = 531f,
                width = 373f,
                rows = 2,
                spacing = 15f,
            )

            text(checkNotNull(a.appearance.score).toInt().toString(), 517f, 498f)
            mark(
                x = listOf(214f, 268f, 311f, 360f, 408f, 466f, 214f, 276f, 376f, 448f, 481f, 514f)[a.color.ordinal],
                y = if (a.color.ordinal < 6) 484f else 473f,
            )
            mark(x = listOf(214f, 244f, 295f, 359f, 419f)[a.clarity.ordinal], y = 462f)
            if (a.particles) mark(x = 456f, y = 462f)
            field(label = nb("backendPdfFoam"), value = a.appearance.description, x = 211f, y = 451f, width = 341f, rows = 1)

            text(checkNotNull(a.flavor.score).toInt().toString(), 517f, 426f)
            field(label = nb("backendPdfFlavor"), value = a.flavor.description, x = 179f, y = 398f, width = 373f, rows = 5, spacing = 15f)
            field(
                label = nb("backendPdfFlavorDeduction"),
                value = a.flavor.deduction,
                x = 179f,
                y = 307f,
                width = 373f,
                rows = 2,
                spacing = 15f,
            )

            text(checkNotNull(a.mouthfeel.score).toInt().toString(), 517f, 274f)
            mark(x = listOf(233f, 262f, 306f)[a.body.ordinal], y = 260f)
            mark(x = listOf(233f, 262f, 290f, 332f, 233f)[a.carbonation.ordinal], y = if (a.carbonation.ordinal == 4) 238f else 249f)
            field(label = nb("backendPdfMouthfeel"), value = a.mouthfeel.description, x = 385f, y = 248f, width = 166f, rows = 2)
            field(label = nb("backendPdfFeedback"), value = review.feedback, x = 179f, y = 199f, width = 373f, rows = 5, spacing = 15f)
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
        val pages = ContinuationPages(document, font, code, round)
        sections.forEach { [label, lines] -> pages.addSection(label, lines) }
        pages.close()
    }

    private inner class ContinuationPages(
        private val document: PDDocument,
        private val font: PDType0Font,
        private val code: String,
        private val round: String,
    ) {
        private var stream: PDPageContentStream? = null
        private lateinit var page: SheetPage
        private var y = 0f

        fun addSection(
            label: String,
            lines: List<String>,
        ) {
            if (y < sectionHeaderLimit) startPage()

            page.text(label, leftMargin, y, sectionTitleSize)
            y -= sectionTitleGap

            lines.forEach { line -> addLine(label, line) }
            y -= sectionGap
        }

        private fun addLine(
            label: String,
            line: String,
        ) {
            if (y < lineLimit) {
                startPage()
                page.text(nb("backendPdfContinued", "label" to label), leftMargin, y, sectionTitleSize)
                y -= sectionTitleGap
            }
            page.text(line, leftMargin, y, bodySize)
            y -= lineGap
        }

        private fun startPage() {
            stream?.close()
            val content = PDPageContentStream(document, PDPage(PDRectangle.A4).also(document::addPage))
            stream = content
            page = SheetPage(content, font, ::nb)
            page.text(nb("backendPdfContinuation"), leftMargin, titleY, titleSize)
            page.text(nb("backendPdfSample", "code" to code), leftMargin, sampleY, sampleSize)
            page.lines(round, roundWidth, roundSize).forEachIndexed { index, line ->
                page.text(line, leftMargin, roundY - roundLineGap * index, roundSize)
            }
            y = contentStartY
        }

        fun close() {
            stream?.close()
            stream = null
        }

        private val leftMargin = 48f
        private val titleY = 790f
        private val sampleY = 765f
        private val roundY = 748f
        private val contentStartY = 710f
        private val sectionHeaderLimit = 79f
        private val lineLimit = 52f
        private val roundWidth = 498f
        private val titleSize = 18f
        private val sampleSize = 11f
        private val sectionTitleSize = 11f
        private val bodySize = 10f
        private val roundSize = 10f
        private val roundLineGap = 13f
        private val sectionTitleGap = 16f
        private val sectionGap = 12f
        private val lineGap = 14f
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
