package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVersionWrite

private val editionHeading = Regex("""(?m)^BJCP (\d{4}) (Beer|Mead|Cider)\s*$""")
private val exportHeader = Regex("""^\d{1,2}\.\d{1,2}\.\d{4},.*Style Guidelines$""")
private val categoryHeading = Regex("""^([CM]?)(\d{1,2})\. ([\p{Lu}\d][\p{Lu}\d &/'()–-]+)$""")
private val styleHeading = Regex("""^([CMX]?)(\d{1,2})([A-Z])?\. (\S.*)$""")
private val variantHeading = Regex("""^(Specialty IPA|Historical Beer): (\S.*)$""")
private val sectionHeading =
    Regex(
        """(?m)^(Overall Impression|Aroma/Flavor|Aroma and Flavor|Aroma|Appearance|Flavor|Mouthfeel|Comments|History|Characteristic Ingredients|Ingredients|Style Comparison|Entry Instructions|Varieties|Vital Statistics|Commercial Examples|Tags):?[ \t]*$""",
    )

private data class SourceStyle(
    val code: String,
    val name: String,
    val text: MutableList<String> = mutableListOf(),
)

private data class SourceCategory(
    val number: Int,
    val name: String,
    val styles: MutableList<SourceStyle> = mutableListOf(),
)

internal fun bjcp(
    text: String,
    beverage: BeverageType,
    requestedEdition: String?,
): StyleVersionWrite {
    val editions = editionHeading.findAll(text).toList()
    val [index, edition] =
        editions
            .withIndex()
            .filter { [_, match] ->
                match.groupValues[2].equals(beverage.name, ignoreCase = true) &&
                    (requestedEdition == null || match.groupValues[1] == requestedEdition)
            }.maxByOrNull { [_, match] -> match.groupValues[1] }
            ?: throw IllegalArgumentException("Missing BJCP edition")
    val lines =
        text
            .substring(edition.range.last + 1, editions.getOrNull(index + 1)?.range?.first ?: text.length)
            .lineSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith("https://styles.bjcp.org/") && !exportHeader.matches(it) }
    val prefix =
        when (beverage) {
            BeverageType.BEER -> ""
            BeverageType.MEAD -> "M"
            BeverageType.CIDER -> "C"
        }
    val categories = mutableListOf<SourceCategory>()
    var current: SourceStyle? = null
    var appendix = false
    for (line in lines) {
        if (line.startsWith("1. Styles Sorted Using") || line == "Style Index") {
            appendix = true
            current = null
        }
        val heading = categoryHeading.matchEntire(line)
        val style = styleHeading.matchEntire(line)
        val variant = variantHeading.matchEntire(line)
        val category = categories.lastOrNull()
        when {
            appendix && prefix.isEmpty() && style?.groupValues?.get(1) == "X" && style.groupValues[3].isEmpty() -> {
                val local = category?.takeIf { it.number == 99 } ?: SourceCategory(99, "Local Styles").also(categories::add)
                current = SourceStyle("X" + style.groupValues[2], style.groupValues[4]).also(local.styles::add)
            }

            appendix && category?.number != 99 -> {
                continue
            }

            heading != null && heading.groupValues[1] == prefix && heading.groupValues[2].toInt() == categories.size + 1 -> {
                categories += SourceCategory(heading.groupValues[2].toInt(), heading.groupValues[3])
                current = null
            }

            !appendix && category != null && style != null && style.groupValues[1] == prefix &&
                style.groupValues[2].toInt() == category.number && style.groupValues[3].isNotEmpty() -> {
                val name = style.groupValues[4]
                val code = style.groupValues[3]
                if (current?.code != code || current.name != name || current.text.isNotEmpty()) {
                    current = SourceStyle(code, name).also(category.styles::add)
                }
            }

            !appendix && prefix.isEmpty() && category != null && variant != null &&
                (
                    (category.number == 21 && variant.groupValues[1] == "Specialty IPA") ||
                        (category.number == 27 && variant.groupValues[1] == "Historical Beer")
                ) -> {
                val name = variant.groupValues[2]
                val prefixCode = if (category.number == 21) "B" else ""
                val code = (prefixCode + name.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }).take(16)
                current = SourceStyle(code, name).also(category.styles::add)
            }

            else -> {
                current?.text?.add(line)
            }
        }
    }
    require(categories.firstOrNull()?.number == 1 && categories.all { it.styles.isNotEmpty() })
    require(categories.size >= if (beverage == BeverageType.BEER) 30 else 2)
    return StyleVersionWrite(
        label = edition.groupValues[1],
        categories =
            categories.map { (number, name, styles) ->
                StyleCategoryData(number = number, name = name, styles = styles.map(::bjcpStyle))
            },
    )
}

private fun bjcpStyle(style: SourceStyle): BeerStyleData {
    val text = style.text.joinToString("\n")
    val headers = sectionHeading.findAll(text).toList()
    require(headers.isNotEmpty()) { "Missing BJCP style sections for ${style.code}" }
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
        (listOf(preamble) + fields.filterKeys { it !in profileFields }.map { [name, value] -> "$name: $value" })
            .filter(String::isNotEmpty)
            .joinToString("\n\n")
    val shared = fields["Aroma/Flavor"] ?: fields["Aroma and Flavor"]
    return BeerStyleData(
        code = style.code,
        name = style.name,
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
