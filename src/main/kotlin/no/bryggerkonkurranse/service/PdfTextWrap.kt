package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.font.PDType0Font

internal class PdfTextWrap(
    private val font: PDType0Font,
) {
    fun lines(
        value: String,
        width: Float,
        size: Float,
    ): List<String> = value.lineSequence().flatMap { paragraph -> wrapParagraph(paragraph, width, size).asSequence() }.toList()

    private fun wrapParagraph(
        paragraph: String,
        width: Float,
        size: Float,
    ): List<String> {
        val lines = mutableListOf<String>()
        var line = StringBuilder()
        var lineWidth = 0f

        fun finishLine() {
            lines += line.toString()
            line = StringBuilder()
            lineWidth = 0f
        }

        paragraph.trim().split(Regex("[\\p{Z}\\s]+")).filter(String::isNotEmpty).forEach { word ->
            val glyphs = safeGlyphs(word)
            val wordWidth = glyphs.sumOf { glyphWidth(it, size).toDouble() }.toFloat()
            val spaceWidth = glyphWidth(" ", size)
            if (line.isNotEmpty() && lineWidth + spaceWidth + wordWidth <= width) {
                line.append(' ')
                lineWidth += spaceWidth
            } else if (line.isNotEmpty()) {
                finishLine()
            }

            glyphs.forEach { glyph ->
                val currentWidth = glyphWidth(glyph, size)
                if (line.isNotEmpty() && lineWidth + currentWidth > width) finishLine()
                line.append(glyph)
                lineWidth += currentWidth
            }
        }

        lines += line.toString()
        return lines
    }

    private fun safeGlyphs(word: String): List<String> =
        word.codePoints().toArray().map { character ->
            val glyph = String(Character.toChars(character))
            if (runCatching { font.getStringWidth(glyph) }.isSuccess) glyph else "[U+${character.toString(16).uppercase()}]"
        }

    private fun glyphWidth(
        glyph: String,
        size: Float,
    ): Float = font.getStringWidth(glyph) * size / 1000
}
