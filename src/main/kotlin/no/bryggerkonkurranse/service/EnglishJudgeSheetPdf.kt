package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.model.JudgeCriterion
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.time.format.DateTimeFormatter
import java.util.Locale

@Component
class EnglishJudgeSheetPdf(
    private val messages: Messages,
) {
    internal fun render(
        competition: String,
        groups: List<JudgeSheetGroup>,
        locale: Locale,
    ): ByteArray =
        PDDocument().use { document ->
            val font =
                ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
                    .inputStream
                    .use { PDType0Font.load(document, it) }

            fun label(key: String) = messages.text(locale, key)
            document.documentInformation.title = "${label("judgingSheet")} – $competition"
            groups.forEach { (entryId, style, reviews, showJudgeNames) ->
                val code =
                    entryId
                        .toString()
                        .replace("-", "")
                        .take(12)
                        .uppercase()
                reviews.forEachIndexed { index, review ->
                    (val a = assessment, val date) = checkNotNull(review.sheet)
                    val sections = mutableListOf<Pair<String, String>>()

                    fun add(
                        key: String,
                        value: String?,
                    ) {
                        if (!value.isNullOrBlank()) sections.add(label(key) to value)
                    }

                    fun option(
                        value: Enum<*>,
                        vararg keys: String,
                    ) = label(keys[value.ordinal])

                    fun criterion(
                        key: String,
                        item: JudgeCriterion,
                        maximum: Int,
                    ) {
                        add(key = key, value = "${checkNotNull(item.score).toInt()} / $maximum")
                        add(key = "feedback", value = item.description)
                        add(key = "reasonForDeduction", value = item.deduction)
                    }
                    add(key = "competition", value = competition)
                    sections.add(messages.text(locale, "sampleCode", mapOf("code" to code)) to "")
                    add(key = "competitionCategory", value = style.categoryName)
                    val styleCode = if (style.code.matches(Regex("[MC]\\d+[A-Z]"))) style.code else "${style.categoryNumber}${style.code}"
                    add(key = "styleLabel", value = "$styleCode · ${style.name}")
                    add(key = "roundName", value = review.roundName)
                    add(key = "date", value = date.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")))
                    add(key = "judgeQualification", value = option(a.qualification, "norbrygg", "bjcp", "shbf", "other", "notCertified"))
                    add(
                        key = "judge",
                        value =
                            review.judgeLabel(showJudgeNames = showJudgeNames, fallbackNumber = index + 1) {
                                messages.text(locale, "backendPdfAnonymous", mapOf("number" to it))
                            },
                    )
                    add(key = "container", value = option(a.container, "glassBottle", "petBottle", "can"))
                    add(key = "fillLevel", value = option(a.fill, "lowLevel", "normal", "high", "filledToTheTop"))
                    add(key = "feedback", value = a.containerComment)
                    criterion(key = "aromaBouquet", item = a.aroma, maximum = 15)
                    criterion(key = "appearance", item = a.appearance, maximum = 5)
                    add(
                        key = "color",
                        value =
                            option(
                                a.color,
                                "paleStraw",
                                "straw",
                                "golden",
                                "amber",
                                "copper",
                                "darkCopper",
                                "reddishBrownBrown",
                                "darkReddishBrownDarkBrown",
                                "redBlackBrownBlack",
                                "black",
                                "pink",
                                "red",
                            ),
                    )
                    add(key = "clarity", value = option(a.clarity, "clear", "slightHaze", "moderateHaze", "heavyHaze", "opaque"))
                    add(key = "particles", value = label(if (a.particles) "backendPdfYes" else "backendPdfNo"))
                    criterion(key = "flavor", item = a.flavor, maximum = 25)
                    criterion(key = "mouthfeel", item = a.mouthfeel, maximum = 5)
                    add(key = "body", value = option(a.body, "light", "medium", "full"))
                    add(key = "carbonation", value = option(a.carbonation, "flat", "lowLevel", "mediumLevel", "high", "overCarbonated"))
                    add(key = "feedback", value = review.feedback)
                    sections.add(
                        messages.text(locale, "totalScoreValue", mapOf("score" to review.score.toString(), "maximum" to "50")) to "",
                    )
                    writeReview(
                        document = document,
                        font = font,
                        title = label("judgingSheet"),
                        code = code,
                        sections = sections,
                    )
                }
            }
            ByteArrayOutputStream().use { output ->
                document.save(output)
                output.toByteArray()
            }
        }

    private fun writeReview(
        document: PDDocument,
        font: PDType0Font,
        title: String,
        code: String,
        sections: List<Pair<String, String>>,
    ) {
        var stream: PDPageContentStream? = null
        var y = 0f

        fun text(
            value: String,
            x: Float,
            y: Float,
            size: Float,
        ) {
            val out = checkNotNull(stream)
            out.beginText()
            out.setFont(font, size)
            out.newLineAtOffset(x, y)
            out.showText(value)
            out.endText()
        }

        fun newPage() {
            stream?.close()
            val page = PDPage(PDRectangle.A4)
            document.addPage(page)
            stream = PDPageContentStream(document, page)
            text(title, 48f, 795f, 17f)
            text(code, 48f, 775f, 10f)
            y = 750f
        }
        val wrapper = PdfTextWrap(font)
        try {
            newPage()
            sections.forEach { [name, value] ->
                if (y < 82f) newPage()
                text(name, 48f, y, 11f)
                y -= 15f
                if (value.isNotEmpty()) {
                    wrapper.lines(value, 498f, 10f).forEach { line ->
                        if (y < 55f) newPage()
                        text(line, 48f, y, 10f)
                        y -= 13f
                    }
                }
                y -= 7f
            }
        } finally {
            stream?.close()
            stream = null
        }
    }
}
