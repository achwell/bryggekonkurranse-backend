package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.util.PdfFontLoader
import org.apache.pdfbox.pdmodel.PDDocument
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.util.Locale

@Component
class EnglishJudgeSheetPdf(
    private val messages: Messages,
) {
    private val pageRenderer = EnglishJudgeSheetPageRenderer()
    private val sections = EnglishJudgeSheetSections(messages)

    internal fun render(
        competition: String,
        groups: List<JudgeSheetGroup>,
        locale: Locale,
    ): ByteArray =
        PDDocument().use { document ->
            val font = PdfFontLoader.loadLiberationSansRegular(document)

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
                    pageRenderer.render(
                        document = document,
                        font = font,
                        title = label("judgingSheet"),
                        code = code,
                        sections =
                            sections.build(
                                competition = competition,
                                entryId = entryId,
                                style = style,
                                review = review,
                                judgeLabel =
                                    review.judgeLabel(showJudgeNames = showJudgeNames, fallbackNumber = index + 1) {
                                        messages.text(locale, "backendPdfAnonymous", mapOf("number" to it))
                                    },
                                locale = locale,
                            ),
                    )
                }
            }
            ByteArrayOutputStream().use { output ->
                document.save(output)
                output.toByteArray()
            }
        }
}
