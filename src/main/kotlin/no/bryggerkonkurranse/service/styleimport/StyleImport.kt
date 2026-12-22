package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleVersionWrite
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.io.StringWriter

internal data class ParsedStyleImport(
    val format: String,
    val version: StyleVersionWrite,
)

internal object StyleImport {
    fun read(
        file: ByteArray,
        beverage: BeverageType,
        edition: String?,
        defaultBjcpEdition: String? = null,
    ): ParsedStyleImport {
        if (!file.startsWithPdf()) {
            require(beverage == BeverageType.BEER && edition == null)
            return ParsedStyleImport("Norbrygg XML", NorbryggXmlImport.read(file))
        }
        return Loader.loadPDF(file).use { pdf ->
            require(!pdf.isEncrypted && pdf.numberOfPages in 1..1500)
            val stripper = PDFTextStripper().apply { endPage = 2 }
            val cover = stripper.getText(pdf)
            val isBa = "Brewers Association" in cover && Regex("""\d{4} Beer Style Guidelines""").containsMatchIn(cover)
            val isBjcp = "styles.bjcp.org/" in cover && "Beer Judge Certification Program" in cover
            val norbryggEdition = Regex("""Utgave\s+(\d{4}-\d{2}-\d{2})""").find(cover)?.groupValues?.get(1)
            val isNorbrygg = norbryggEdition != null
            require(isBa || isBjcp || isNorbrygg)
            val output =
                object : StringWriter() {
                    override fun write(
                        str: String,
                        off: Int,
                        len: Int,
                    ) {
                        require(buffer.length + len <= 5_000_000)
                        super.write(str, off, len)
                    }

                    override fun write(str: String) = write(str, 0, str.length)
                }
            stripper.endPage = pdf.numberOfPages
            if (isNorbrygg) {
                require(beverage == BeverageType.BEER && edition == null)
                stripper.sortByPosition = false
                stripper.writeText(pdf, output)
                ParsedStyleImport("Norbrygg PDF", norbryggPdf(output.toString(), norbryggEdition))
            } else {
                stripper.sortByPosition = isBjcp
                stripper.writeText(pdf, output)
                if (isBjcp) {
                    ParsedStyleImport("BJCP PDF", bjcp(output.toString(), beverage, edition ?: defaultBjcpEdition))
                } else {
                    require(beverage == BeverageType.BEER && edition == null)
                    ParsedStyleImport("Brewers Association PDF", brewersAssociation(output.toString()))
                }
            }
        }
    }

    private fun ByteArray.startsWithPdf() = size >= 5 && decodeToString(0, 5) == "%PDF-"

}
