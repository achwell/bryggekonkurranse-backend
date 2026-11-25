package no.bryggerkonkurranse.service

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
import java.util.UUID

internal data class JudgeSheetGroup(
    val entryId: UUID,
    val style: RegisteredBeerStyle,
    val reviews: List<PublishedReview>,
)

@Component
class JudgeSheetPdf {
    private val template by lazy { ClassPathResource("pdf/Dommerskjema.pdf").contentAsByteArray }
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu")

    internal fun render(competition: String, groups: List<JudgeSheetGroup>): ByteArray =
        Loader.loadPDF(template).use { source ->
            PDDocument().use { document ->
                val font = ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                    .inputStream.use { PDType0Font.load(document, it) }
                val templatePage = source.getPage(0)
                document.documentInformation.title = "Dommerskjema – $competition"
                groups.forEach { (entryId, style, reviews) ->
                    val code = entryId.toString().replace("-", "").take(12).uppercase()
                    reviews.forEachIndexed { index, review ->
                        // Import a fresh copy of the original page for each published assessment.
                        val page = document.importPage(templatePage)
                        page.resources = templatePage.resources
                        val overflow = PDPageContentStream(document, page, AppendMode.APPEND, true, true).use { stream ->
                            fill(SheetPage(stream, font), competition, style, code, review)
                        }
                        if (overflow.isNotEmpty()) {
                            addContinuation(document, font, code, review.roundName ?: "Bedømming ${index + 1}", overflow)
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
    ): List<Pair<String, List<String>>> = with(page) {
        val sheet = checkNotNull(review.sheet)
        val a = sheet.assessment
        field("Konkurranse", competition, 237f, 772f, 134f, 1)
        field("Konkurranseklasse", style.categoryName, 265f, 750f, 106f, 1)
        text("Anonymisert", 243f, 728f)
        text(code, 448f, 772f)
        val styleCode = if (style.code.matches(Regex("[MC]\\d+[A-Z]"))) style.code else "${style.categoryNumber}${style.code}"
        field("Øltype", "$styleCode · ${style.name}", 417f, 750f, 135f, 1)
        text(sheet.date.format(dateFormat), 408f, 728f)
        review.roundName?.let { field("Runde", "Runde ${it}", 179f, 782f, 374f, 1) }

        mark(listOf(179f, 271f, 342f, 413f, 484f)[a.qualification.ordinal], 694f)
        mark(listOf(233f, 284f, 334f)[a.container.ordinal], 656f)
        mark(listOf(233f, 261f, 301f, 331f)[a.fill.ordinal], 645f)
        field("Kommentar om beholder", a.containerComment, 385f, 644f, 166f, 2)
        text(checkNotNull(a.aroma.score).toPlainString(), 517f, 620f)
        field("Aroma", a.aroma.description, 179f, 592f, 373f, 3, 15f)
        field("Aroma – begrunnelse for trekk", a.aroma.deduction, 179f, 531f, 373f, 2, 15f)

        text(checkNotNull(a.appearance.score).toPlainString(), 517f, 498f)
        mark(
            listOf(214f, 268f, 311f, 360f, 408f, 466f, 214f, 276f, 376f, 448f, 481f, 514f)[a.color.ordinal],
            if (a.color.ordinal < 6) 484f else 473f,
        )
        mark(listOf(214f, 244f, 295f, 359f, 419f)[a.clarity.ordinal], 462f)
        if (a.particles) mark(456f, 462f)
        field("Skum", a.appearance.description, 211f, 451f, 341f, 1)

        text(checkNotNull(a.flavor.score).toPlainString(), 517f, 426f)
        field("Smak", a.flavor.description, 179f, 398f, 373f, 5, 15f)
        field("Smak – begrunnelse for trekk", a.flavor.deduction, 179f, 307f, 373f, 2, 15f)

        text(checkNotNull(a.mouthfeel.score).toPlainString(), 517f, 274f)
        mark(listOf(233f, 262f, 306f)[a.body.ordinal], 260f)
        mark(listOf(233f, 262f, 290f, 332f, 233f)[a.carbonation.ordinal], if (a.carbonation.ordinal == 4) 238f else 249f)
        field("Fysisk følelse i munnen", a.mouthfeel.description, 385f, 248f, 166f, 2)
        field("Andre tilbakemeldinger til bryggeren", review.feedback, 179f, 199f, 373f, 5, 15f)
        text(review.score.toString(), 514f, 118f)

        if (overflow.isNotEmpty()) text("Merknader fortsetter på neste side.", 179f, 102f, 8f)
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
                return SheetPage(content, font).also {
                    it.text("Dommerskjema – fortsettelse", 48f, 790f, 18f)
                    it.text("Prøve $code", 48f, 765f, 11f)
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
                        layout.text("$label (forts.)", 48f, y, 11f)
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

    private class SheetPage(private val stream: PDPageContentStream, private val font: PDType0Font) {
        val overflow = mutableListOf<Pair<String, List<String>>>()

        fun text(value: String, x: Float, y: Float, size: Float = 9f) {
            stream.beginText()
            stream.setFont(font, size)
            stream.newLineAtOffset(x, y)
            stream.showText(value)
            stream.endText()
        }

        fun mark(x: Float, y: Float) {
            stream.setLineWidth(1f)
            stream.moveTo(x + 1, y + 3)
            stream.lineTo(x + 3, y + 1)
            stream.lineTo(x + 7, y + 6)
            stream.stroke()
        }

        fun field(label: String, value: String?, x: Float, y: Float, width: Float, rows: Int, spacing: Float = 11f) {
            if (value.isNullOrBlank()) return
            val wrapped = lines(value, width, 9f)
            wrapped.take(rows).forEachIndexed { index, line -> text(line, x, y - spacing * index) }
            if (wrapped.size > rows) extra("$label (forts.)", wrapped.drop(rows).joinToString("\n"))
        }

        fun extra(label: String, value: String?) {
            if (!value.isNullOrBlank()) overflow.add(label to lines(value, 498f, 10f))
        }

        fun lines(value: String, width: Float, size: Float): List<String> =
            value.lineSequence().flatMap { paragraph ->
                sequence {
                    var line = ""
                    var used = 0f
                    for (word in paragraph.trim().split(Regex("[\\p{Z}\\s]+"))) {
                        val safe = word.codePoints().toArray().map { character ->
                            val glyph = String(Character.toChars(character))
                            if (runCatching { font.getStringWidth(glyph) }.isSuccess) glyph
                            else "[U+${character.toString(16).uppercase()}]"
                        }
                        val wordWidth = safe.sumOf { font.getStringWidth(it).toDouble() }.toFloat() * size / 1000
                        val spaceWidth = font.getStringWidth(" ") * size / 1000
                        if (line.isNotEmpty()) {
                            if (used + spaceWidth + wordWidth > width) {
                                yield(line)
                                line = ""
                                used = 0f
                            } else {
                                line += " "
                                used += spaceWidth
                            }
                        }
                        safe.forEach { glyph ->
                            val glyphWidth = font.getStringWidth(glyph) * size / 1000
                            if (line.isNotEmpty() && used + glyphWidth > width) {
                                yield(line)
                                line = ""
                                used = 0f
                            }
                            line += glyph
                            used += glyphWidth
                        }
                    }
                    yield(line)
                }
            }.toList()
    }
}
