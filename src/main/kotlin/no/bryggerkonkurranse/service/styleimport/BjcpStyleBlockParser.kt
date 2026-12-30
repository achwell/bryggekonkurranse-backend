package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleProfileData

internal object BjcpStyleBlockParser {
    private val sectionHeading =
        Regex(
            """(?m)^(Overall Impression|Aroma/Flavor|Aroma and Flavor|Aroma|Appearance|Flavor|Mouthfeel|Comments|History|Characteristic Ingredients|Ingredients|Style Comparison|Entry Instructions|Varieties|Vital Statistics|Commercial Examples|Tags):?[ \t]*$""",
        )

    fun parse(
        code: String,
        name: String,
        lines: List<String>,
    ): BeerStyleData {
        val text = lines.joinToString("\n")
        val headers = sectionHeading.findAll(text).toList()
        require(headers.isNotEmpty()) { "Missing BJCP style sections for $code" }
        val fields =
            headers
                .mapIndexed { index, header ->
                    header.groupValues[1] to
                        text
                            .substring(header.range.last + 1, headers.getOrNull(index + 1)?.range?.first ?: text.length)
                            .pdfParagraph()
                }.toMap()
        val stats = fields["Vital Statistics"].orEmpty()
        val profileFields = setOf("Aroma", "Aroma/Flavor", "Aroma and Flavor", "Appearance", "Flavor", "Mouthfeel", "Commercial Examples")
        val preamble = text.substring(0, headers.first().range.first).pdfParagraph()
        val notes =
            (listOf(preamble) + fields.filterKeys { it !in profileFields }.map { [field, value] -> "$field: $value" })
                .filter(String::isNotEmpty)
                .joinToString("\n\n")
        val shared = fields["Aroma/Flavor"] ?: fields["Aroma and Flavor"]
        return BeerStyleData(
            code = code,
            name = name,
            notes = notes.ifEmpty { null },
            vitals =
                vitals(
                    stats.pdfRange("""\bOG:\s*""", """[01]\.\d{3}"""),
                    stats.pdfRange("""\bFG:\s*""", """[01]\.\d{3}"""),
                    stats.pdfRange("""\bABV:\s*"""),
                    stats.pdfRange("""\bIBUs?:\s*"""),
                    stats.pdfRange("""\bSRM:\s*""").toEbc(),
                ),
            profile =
                StyleProfileData(
                    aroma = fields["Aroma"] ?: shared,
                    look = fields["Appearance"],
                    flavor = fields["Flavor"] ?: shared,
                    mouthfeel = fields["Mouthfeel"],
                    examples = fields["Commercial Examples"],
                ),
        )
    }
}
