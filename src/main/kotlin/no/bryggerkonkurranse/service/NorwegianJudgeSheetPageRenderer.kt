package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType0Font
import java.time.format.DateTimeFormatter

internal class NorwegianJudgeSheetPageRenderer(
    private val translate: (String, Array<out Pair<String, String>>) -> String,
) {
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu")

    fun render(
        stream: PDPageContentStream,
        font: PDType0Font,
        competition: String,
        style: RegisteredBeerStyle,
        code: String,
        review: PublishedReview,
        judgeLabel: String,
    ): List<Pair<String, List<String>>> = fill(PdfPageCanvas(stream, font, translate), competition, style, code, review, judgeLabel)

    private fun tr(
        key: String,
        vararg values: Pair<String, String>,
    ) = translate(key, values)

    private fun fill(
        page: PdfPageCanvas,
        competition: String,
        style: RegisteredBeerStyle,
        code: String,
        review: PublishedReview,
        judgeLabel: String,
    ): List<Pair<String, List<String>>> =
        with(page) {
            (val a = assessment, val date) = checkNotNull(review.sheet)
            field(label = tr("backendPdfCompetition"), value = competition, x = 237f, y = 772f, width = 134f, rows = 1)
            field(label = tr("backendPdfCategory"), value = style.categoryName, x = 265f, y = 750f, width = 106f, rows = 1)
            field(label = tr("judge"), value = judgeLabel, x = 243f, y = 728f, width = 151f, rows = 1)
            text(code, 448f, 772f)
            val styleCode = if (style.code.matches(Regex("[MC]\\d+[A-Z]"))) style.code else "${style.categoryNumber}${style.code}"
            field(label = tr("backendPdfStyle"), value = "$styleCode · ${style.name}", x = 417f, y = 750f, width = 135f, rows = 1)
            text(date.format(dateFormat), 408f, 728f)
            review.roundName?.let { round ->
                field(
                    label = tr("backendPdfRound"),
                    value = tr("backendPdfRoundValue", "round" to round),
                    x = 179f,
                    y = 782f,
                    width = 374f,
                    rows = 1,
                )
            }

            mark(x = listOf(179f, 271f, 342f, 413f, 484f)[a.qualification.ordinal], y = 694f)
            mark(x = listOf(233f, 284f, 334f)[a.container.ordinal], y = 656f)
            mark(x = listOf(233f, 261f, 301f, 331f)[a.fill.ordinal], y = 645f)
            field(label = tr("backendPdfContainerComment"), value = a.containerComment, x = 385f, y = 644f, width = 166f, rows = 2)
            text(checkNotNull(a.aroma.score).toInt().toString(), 517f, 620f)
            field(label = tr("backendPdfAroma"), value = a.aroma.description, x = 179f, y = 592f, width = 373f, rows = 3, spacing = 15f)
            field(
                label = tr("backendPdfAromaDeduction"),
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
            field(label = tr("backendPdfFoam"), value = a.appearance.description, x = 211f, y = 451f, width = 341f, rows = 1)

            text(checkNotNull(a.flavor.score).toInt().toString(), 517f, 426f)
            field(label = tr("backendPdfFlavor"), value = a.flavor.description, x = 179f, y = 398f, width = 373f, rows = 5, spacing = 15f)
            field(
                label = tr("backendPdfFlavorDeduction"),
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
            field(label = tr("backendPdfMouthfeel"), value = a.mouthfeel.description, x = 385f, y = 248f, width = 166f, rows = 2)
            field(label = tr("backendPdfFeedback"), value = review.feedback, x = 179f, y = 199f, width = 373f, rows = 5, spacing = 15f)
            text(review.score.toString(), 514f, 118f)

            if (overflow.isNotEmpty()) text(tr("backendPdfOverflow"), 179f, 102f, 8f)
            overflow
        }
}
