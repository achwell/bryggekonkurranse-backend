package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font

internal class EnglishJudgeSheetPageRenderer {
    fun render(
        document: PDDocument,
        font: PDType0Font,
        title: String,
        code: String,
        sections: List<Pair<String, String>>,
    ) {
        var stream: PDPageContentStream? = null
        lateinit var canvas: PdfPageCanvas
        var y = 0f

        fun text(
            value: String,
            x: Float,
            y: Float,
            size: Float,
        ) {
            canvas.text(value, x, y, size)
        }

        fun newPage() {
            stream?.close()
            val page = PDPage(PDRectangle.A4)
            document.addPage(page)
            stream = PDPageContentStream(document, page)
            canvas = PdfPageCanvas(stream, font)
            text(title, 48f, 795f, 17f)
            text(code, 48f, 775f, 10f)
            y = 750f
        }

        try {
            newPage()
            sections.forEach { [name, value] ->
                if (y < 82f) newPage()
                text(name, 48f, y, 11f)
                y -= 15f
                if (value.isNotEmpty()) {
                    canvas.lines(value, 498f, 10f).forEach { line ->
                        if (y < 55f) newPage()
                        text(line, 48f, y, 10f)
                        y -= 13f
                    }
                }
                y -= 7f
            }
        } finally {
            stream?.close()
        }
    }
}
