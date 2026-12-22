package no.bryggerkonkurranse.util

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.springframework.core.io.ClassPathResource

internal object PdfFontLoader {
    fun loadLiberationSansRegular(document: PDDocument): PDType0Font =
        ClassPathResource("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
            .inputStream
            .use { PDType0Font.load(document, it) }
}
