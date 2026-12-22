package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.time.LocalDate
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

internal object NorbryggXmlImport {
    fun read(file: ByteArray): StyleVersionWrite {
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
        val label = LocalDate.parse(root.norbryggRequiredText("version")).toString()
        val categories =
            root.norbryggChildren("type").mapIndexed { categoryIndex, category ->
                val styles =
                    category.norbryggChildren("style").map(NorbryggXmlStyleMapper::map)
                require(styles.isNotEmpty())
                StyleCategoryData(
                    number = category.norbryggText("type_number")?.toIntOrNull() ?: (categoryIndex + 1),
                    name = category.norbryggRequiredText("type_name"),
                    styles = styles,
                )
            }
        require(categories.isNotEmpty())
        return StyleVersionWrite(label = label, categories = categories)
    }

    private const val NORBRYGG_NAMESPACE = "https://norbrygg.no/typedefinisjoner"
}
