package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType0Font

internal class PdfPageCanvas(
    private val stream: PDPageContentStream,
    private val font: PDType0Font,
    private val translate: (String, Array<out Pair<String, String>>) -> String = { key, _ -> key },
) {
    private val wrapper = PdfTextWrap(font)
    private val pendingOverflow = mutableListOf<Pair<String, List<String>>>()

    val overflow: List<Pair<String, List<String>>>
        get() = pendingOverflow.toList()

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
        if (wrapped.size > rows) extra(translate("backendPdfContinued", arrayOf("label" to label)), wrapped.drop(rows).joinToString("\n"))
    }

    fun extra(
        label: String,
        value: String?,
    ) {
        if (!value.isNullOrBlank()) pendingOverflow.add(label to lines(value, 498f, 10f))
    }

    fun lines(
        value: String,
        width: Float,
        size: Float,
    ): List<String> = wrapper.lines(value, width, size)
}
