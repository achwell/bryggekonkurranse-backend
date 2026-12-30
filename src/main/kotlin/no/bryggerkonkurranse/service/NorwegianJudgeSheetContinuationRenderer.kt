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
    private lateinit var page: PdfPageCanvas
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
        if (y < SECTION_HEADER_LIMIT) startPage()

        page.text(label, LEFT_MARGIN, y, SECTION_TITLE_SIZE)
        y -= SECTION_TITLE_GAP

        lines.forEach { line -> addLine(label, line) }
        y -= SECTION_GAP
    }

    private fun addLine(
        label: String,
        line: String,
    ) {
        if (y < LINE_LIMIT) {
            startPage()
            page.text(text("backendPdfContinued", arrayOf("label" to label)), LEFT_MARGIN, y, SECTION_TITLE_SIZE)
            y -= SECTION_TITLE_GAP
        }
        page.text(line, LEFT_MARGIN, y, BODY_SIZE)
        y -= LINE_GAP
    }

    private fun startPage() {
        stream?.close()
        val content = PDPageContentStream(document, PDPage(PDRectangle.A4).also(document::addPage))
        stream = content
        page = PdfPageCanvas(content, font)
        page.text(text("backendPdfContinuation", emptyArray()), LEFT_MARGIN, TITLE_Y, TITLE_SIZE)
        page.text(text("backendPdfSample", arrayOf("code" to code)), LEFT_MARGIN, SAMPLE_Y, SAMPLE_SIZE)
        page.lines(round, ROUND_WIDTH, ROUND_SIZE).forEachIndexed { index, line ->
            page.text(line, LEFT_MARGIN, ROUND_Y - ROUND_LINE_GAP * index, ROUND_SIZE)
        }
        y = CONTENT_START_Y
    }

    private companion object {
        const val LEFT_MARGIN = 48f
        const val TITLE_Y = 790f
        const val SAMPLE_Y = 765f
        const val ROUND_Y = 748f
        const val CONTENT_START_Y = 710f
        const val SECTION_HEADER_LIMIT = 79f
        const val LINE_LIMIT = 52f
        const val ROUND_WIDTH = 498f
        const val TITLE_SIZE = 18f
        const val SAMPLE_SIZE = 11f
        const val SECTION_TITLE_SIZE = 11f
        const val BODY_SIZE = 10f
        const val ROUND_SIZE = 10f
        const val ROUND_LINE_GAP = 13f
        const val SECTION_TITLE_GAP = 16f
        const val SECTION_GAP = 12f
        const val LINE_GAP = 14f
    }
}
