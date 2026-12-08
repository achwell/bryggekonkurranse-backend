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
                    val sheet = checkNotNull(review.sheet)
                    val a = sheet.assessment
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
                        add(key, "${checkNotNull(item.score).toInt()} / $maximum")
                        add("feedback", item.description)
                        add("reasonForDeduction", item.deduction)
                    }
                    add("competition", competition)
                    sections.add(messages.text(locale, "sampleCode", mapOf("code" to code)) to "")
                    add("competitionCategory", style.categoryName)
                    val styleCode = if (style.code.matches(Regex("[MC]\\d+[A-Z]"))) style.code else "${style.categoryNumber}${style.code}"
                    add("styleLabel", "$styleCode · ${style.name}")
                    add("roundName", review.roundName)
                    add("date", sheet.date.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")))
                    add("judgeQualification", option(a.qualification, "norbrygg", "bjcp", "shbf", "other", "notCertified"))
                    add(
                        "judge",
                        review.judgeLabel(showJudgeNames, index + 1) {
                            messages.text(locale, "backendPdfAnonymous", mapOf("number" to it))
                        },
                    )
                    add("container", option(a.container, "glassBottle", "petBottle", "can"))
                    add("fillLevel", option(a.fill, "lowLevel", "normal", "high", "filledToTheTop"))
                    add("feedback", a.containerComment)
                    criterion("aromaBouquet", a.aroma, 15)
                    criterion("appearance", a.appearance, 5)
                    add(
                        "color",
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
                    add("clarity", option(a.clarity, "clear", "slightHaze", "moderateHaze", "heavyHaze", "opaque"))
                    add("particles", label(if (a.particles) "backendPdfYes" else "backendPdfNo"))
                    criterion("flavor", a.flavor, 25)
                    criterion("mouthfeel", a.mouthfeel, 5)
                    add("body", option(a.body, "light", "medium", "full"))
                    add("carbonation", option(a.carbonation, "flat", "lowLevel", "mediumLevel", "high", "overCarbonated"))
                    add("feedback", review.feedback)
                    sections.add(
                        messages.text(locale, "totalScoreValue", mapOf("score" to review.score.toString(), "maximum" to "50")) to "",
                    )
                    writeReview(document, font, label("judgingSheet"), code, sections)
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
            sections.forEach { (name, value) ->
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
