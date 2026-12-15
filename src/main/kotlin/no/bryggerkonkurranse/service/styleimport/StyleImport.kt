package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.w3c.dom.Element
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.io.StringWriter
import java.time.LocalDate
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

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
            return ParsedStyleImport("Norbrygg XML", norbrygg(file))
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

    private fun norbrygg(file: ByteArray): StyleVersionWrite {
        val factory =
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
                setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
                isXIncludeAware = false
            }
        val parser =
            factory.newDocumentBuilder().apply {
                setErrorHandler(
                    object : DefaultHandler() {
                        override fun error(e: SAXParseException) = throw e

                        override fun fatalError(e: SAXParseException) = throw e
                    },
                )
            }
        val root = file.inputStream().use { parser.parse(it).documentElement }
        require(root.localName == "styles" && root.namespaceURI == NORBRYGG_NAMESPACE)
        val label = LocalDate.parse(root.requiredText("version")).toString()
        val categories =
            root.children("type").mapIndexed { categoryIndex, category ->
                val styles =
                    category.children("style").map { style ->
                        BeerStyleData(
                            code = style.requiredText("style_letter"),
                            name = style.requiredText("name"),
                            updated = style.text("updated")?.let(LocalDate::parse),
                            updatedNotes = style.text("updated_notes"),
                            notes = style.text("notes"),
                            vitals =
                                style.children("vitals").singleOrNull()?.let { v ->
                                    fun number(name: String) = v.text(name)?.toDouble()
                                    StyleVitalsData(
                                        ogMin = number("og_min"),
                                        ogMax = number("og_max"),
                                        fgMin = number("fg_min"),
                                        fgMax = number("fg_max"),
                                        abvMin = number("abv_min"),
                                        abvMax = number("abv_max"),
                                        ibuMin = number("ibu_min"),
                                        ibuMax = number("ibu_max"),
                                        ebcMin = number("ebc_min"),
                                        ebcMax = number("ebc_max"),
                                    )
                                },
                            profile =
                                style.children("profile").singleOrNull()?.let {
                                    StyleProfileData(
                                        aroma = it.text("aroma"),
                                        look = it.text("look"),
                                        flavor = it.text("flavor"),
                                        mouthfeel = it.text("mouthfeel"),
                                        examples = it.text("examples"),
                                    )
                                },
                        )
                    }
                require(styles.isNotEmpty())
                StyleCategoryData(
                    number = category.text("type_number")?.toIntOrNull() ?: (categoryIndex + 1),
                    name = category.requiredText("type_name"),
                    styles = styles,
                )
            }
        require(categories.isNotEmpty())
        return StyleVersionWrite(label = label, categories = categories)
    }

    private fun Element.children(name: String): List<Element> =
        (0 until childNodes.length)
            .mapNotNull { childNodes.item(it) as? Element }
            .filter { it.namespaceURI == NORBRYGG_NAMESPACE && it.localName == name }

    private fun Element.text(name: String) =
        children(name)
            .singleOrNull()
            ?.textContent
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun Element.requiredText(name: String) = requireNotNull(text(name))

    private const val NORBRYGG_NAMESPACE = "https://norbrygg.no/typedefinisjoner"
}
