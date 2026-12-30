package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleProfileData

private val baFields =
    Regex(
        """(?m)^(Color|Clarity|Perceived Malt Aroma & Flavor|Perceived Hop Aroma & Flavor|Perceived [Bb]itterness|Fermentation Characteristics|Body):\s*""",
    )
private val baStats = Regex("""(?m)^Original Gravity""")

internal object BrewersAssociationStyleParser {
    fun parse(
        code: String,
        name: String,
        lines: List<String>,
    ): BeerStyleData {
        val text = lines.filterNot { it.all(Char::isDigit) }.joinToString("\n")
        val statStart = baStats.find(text)?.range?.first ?: text.length
        val stats = text.substring(statStart).pdfParagraph()
        val prose = text.substring(0, statStart)
        val headings = baFields.findAll(prose).toList()
        require(headings.isNotEmpty() || stats.isNotEmpty())
        val fields =
            headings
                .mapIndexed { index, field ->
                    field.groupValues[1].lowercase() to
                        prose
                            .substring(
                                field.range.last + 1,
                                headings.getOrNull(index + 1)?.range?.first ?: prose.length,
                            ).pdfParagraph()
                }.toMap()

        fun combine(vararg labels: String) =
            labels
                .mapNotNull { label ->
                    fields[label.lowercase()]?.takeIf(String::isNotBlank)?.let { "$label: $it" }
                }.joinToString("\n")
                .ifEmpty { null }

        val ebc = stats.pdfRange("""\((?=[\d.]+(?:\s*[-–—]\s*[\d.]+)?\s+EBC\))""")
        return BeerStyleData(
            code = code,
            name = name,
            notes = text.trim().takeIf(String::isNotEmpty),
            vitals =
                vitals(
                    stats.pdfRange("""Original Gravity\s*(?:\([^)]*\))?\s*""", """[01]\.\d{3}"""),
                    stats.pdfRange("""(?:Final Gravity|Apparent Extract)\s*(?:\([^)]*\))?\s*""", """[01]\.\d{3}"""),
                    stats.pdfRange("""\((?=[\d.]+%?(?:\s*[-–—]\s*[\d.]+)?%\))"""),
                    stats.pdfRange("""Hop Bitterness\s*\(IBU\)\s*"""),
                    if (ebc.first != null) ebc else stats.pdfRange("""Color SRM\s*\(EBC\)\s*""").toEbc(),
                ),
            profile =
                StyleProfileData(
                    aroma = combine("Perceived Malt Aroma & Flavor", "Perceived Hop Aroma & Flavor"),
                    look = combine("Color", "Clarity"),
                    flavor = combine("Perceived Malt Aroma & Flavor", "Perceived Hop Aroma & Flavor", "Perceived bitterness"),
                    mouthfeel = combine("Body", "Fermentation Characteristics"),
                ),
        )
    }
}
