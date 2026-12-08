package no.bryggerkonkurranse.service

import org.apache.pdfbox.pdmodel.font.PDType0Font

internal class PdfTextWrap(
    private val font: PDType0Font,
) {
    fun lines(
        value: String,
        width: Float,
        size: Float,
    ): List<String> =
        value
            .lineSequence()
            .flatMap { paragraph ->
                sequence {
                    var line = ""
                    var used = 0f
                    for (word in paragraph.trim().split(Regex("[\\p{Z}\\s]+"))) {
                        val safe =
                            word.codePoints().toArray().map { character ->
                                val glyph = String(Character.toChars(character))
                                if (runCatching { font.getStringWidth(glyph) }.isSuccess) {
                                    glyph
                                } else {
                                    "[U+${character.toString(16).uppercase()}]"
                                }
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
