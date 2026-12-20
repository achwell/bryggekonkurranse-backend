package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font

internal class NorwegianJudgeSheetContinuationRenderer(
    private val document: PDDocument,
    private val font: PDType0Font,
    private val code: String,
    private val round: String,
    private val text: (String, Array<out Pair<String, String>>) -> String,
) {
    private var stream: PDPageContentStream? = null
    private lateinit var page: ContinuationPage
    private var y = 0f

    fun render(sections: List<Pair<String, List<String>>>) {
        try {
            sections.forEach { [label, lines] -> addSection(label, lines) }
        } finally {
            stream?.close()
            stream = null
        }
    }

    private fun addSection(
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
            page.text(text("backendPdfContinued", arrayOf("label" to label)), leftMargin, y, sectionTitleSize)
            y -= sectionTitleGap
        }
        page.text(line, leftMargin, y, bodySize)
        y -= lineGap
    }

    private fun startPage() {
        stream?.close()
        val content = PDPageContentStream(document, PDPage(PDRectangle.A4).also(document::addPage))
        stream = content
        page = ContinuationPage(content, font)
        page.text(text("backendPdfContinuation", emptyArray()), leftMargin, titleY, titleSize)
        page.text(text("backendPdfSample", arrayOf("code" to code)), leftMargin, sampleY, sampleSize)
        page.lines(round, roundWidth, roundSize).forEachIndexed { index, line ->
            page.text(line, leftMargin, roundY - roundLineGap * index, roundSize)
        }
        y = contentStartY
    }

    private class ContinuationPage(
        private val stream: PDPageContentStream,
        private val font: PDType0Font,
    ) {
        private val wrapper = PdfTextWrap(font)

        fun text(
            value: String,
            x: Float,
            y: Float,
            size: Float,
        ) {
            stream.beginText()
            stream.setFont(font, size)
            stream.newLineAtOffset(x, y)
            stream.showText(value)
            stream.endText()
        }

        fun lines(
            value: String,
            width: Float,
            size: Float,
        ): List<String> = wrapper.lines(value, width, size)
    }

    private companion object {
        const val leftMargin = 48f
        const val titleY = 790f
        const val sampleY = 765f
        const val roundY = 748f
        const val contentStartY = 710f
        const val sectionHeaderLimit = 79f
        const val lineLimit = 52f
        const val roundWidth = 498f
        const val titleSize = 18f
        const val sampleSize = 11f
        const val sectionTitleSize = 11f
        const val bodySize = 10f
        const val roundSize = 10f
        const val roundLineGap = 13f
        const val sectionTitleGap = 16f
        const val sectionGap = 12f
        const val lineGap = 14f
    }
}
